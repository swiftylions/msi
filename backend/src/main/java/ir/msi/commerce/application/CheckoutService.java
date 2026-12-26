package ir.msi.commerce.application;

import ir.msi.commerce.domain.PurchaseOrder;
import ir.msi.commerce.infrastructure.PurchaseOrderRepository;
import ir.msi.communication.application.NotificationService;
import ir.msi.communication.domain.Notification.Kind;
import ir.msi.education.application.CourseService;
import ir.msi.education.domain.Course;
import ir.msi.entitlement.application.PurchaseAccess;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.marketplace.application.CatalogService;
import ir.msi.marketplace.application.CollaboratorService;
import ir.msi.marketplace.application.PricingService;
import ir.msi.marketplace.domain.Quote;
import ir.msi.paymentfinance.application.PaymentGateway;
import ir.msi.paymentfinance.application.PaymentGateway.GatewayException;
import ir.msi.paymentfinance.application.PaymentGateway.Verification;
import ir.msi.paymentfinance.application.PaymentService;
import ir.msi.paymentfinance.application.WalletService;
import ir.msi.paymentfinance.domain.PaymentAttempt;
import ir.msi.paymentfinance.domain.PaymentAttempt.Disposition;
import ir.msi.paymentfinance.domain.PaymentAttempt.State;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Buying a course (Build Spec §5). Calls to the bank happen outside database transactions; only the bank's answer to
 * verify, never the browser's return, makes an order paid.
 */
@Service
public class CheckoutService {

    public record Started(UUID orderId, String paymentUrl) {
    }

    /** What the buyer is told. */
    public enum Payment {
        PENDING, PAID, FAILED, UNKNOWN, REVIEW, REFUNDED
    }

    public record OrderView(UUID id, UUID courseId, String courseTitle, long amountRial, Payment payment) {
    }

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);
    /** SEP's "already verified": the first answer was lost, or two requests raced. */
    private static final int ALREADY_VERIFIED = 2;

    private final PurchaseOrderRepository orders;
    private final PaymentService payments;
    private final PurchaseAccess access;
    private final WalletService wallets;
    private final PricingService pricing;
    private final CatalogService catalog;
    private final CollaboratorService collaborators;
    private final CourseService courses;
    private final UserAdministrationService accounts;
    private final NotificationService notifications;
    private final TransactionTemplate transaction;
    private final String publicUrl;
    private final Duration orderExpiry;

    CheckoutService(PurchaseOrderRepository orders, PaymentService payments, PurchaseAccess access,
            WalletService wallets, PricingService pricing, CatalogService catalog, CollaboratorService collaborators, CourseService courses, UserAdministrationService accounts,
            NotificationService notifications, PlatformTransactionManager transactions, @Value("${msi.payment.public-url}") String publicUrl,
            @Value("${msi.checkout.order-expiry}") Duration orderExpiry) {
        this.orders = orders;
        this.payments = payments;
        this.access = access;
        this.wallets = wallets;
        this.pricing = pricing;
        this.catalog = catalog;
        this.collaborators = collaborators;
        this.courses = courses;
        this.accounts = accounts;
        this.notifications = notifications;
        this.transaction = new TransactionTemplate(transactions);
        this.publicUrl = publicUrl;
        this.orderExpiry = orderExpiry;
    }

    public Started buy(UUID buyerId, UUID courseId) {
        PaymentGateway gateway = payments.gateway();
        PaymentAttempt attempt = transaction.execute(tx -> open(buyerId, courseId));
        String token;
        try {
            token = gateway.requestToken(attempt.getAmountRial(), attempt.getId().toString(),
                    publicUrl + "/api/payments/saman/callback",
                    accounts.phones(List.of(buyerId)).get(buyerId));
        } catch (GatewayException e) {
            log.warn("token request failed for attempt {}", attempt.getId(), e);
            transaction.executeWithoutResult(tx -> attempt(attempt.getId()).initiationFailed(e.getMessage()));
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "the bank did not answer");
        }
        transaction.executeWithoutResult(tx -> attempt(attempt.getId()).redirected(token));
        return new Started(attempt.getOrderId(), gateway.paymentUrl(token));
    }

    /** Paid wholly from the deposit wallet: no bank, so it is done in one transaction. */
    public OrderView buyWithWallet(UUID buyerId, UUID courseId) {
        UUID orderId = transaction.execute(tx -> {
            orders.lockPurchase(buyerId + ":" + courseId);
            PurchaseOrder order = newOrder(buyerId, courseId);
            wallets.spend(buyerId, order.getId(), order.getAmountRial());
            complete(order);
            return order.getId();
        });
        return view(buyerId, orderId);
    }

    private PaymentAttempt open(UUID buyerId, UUID courseId) {
        PurchaseOrder order = newOrder(buyerId, courseId);
        return payments.start(order.getId(), order.getAmountRial());
    }

    private PurchaseOrder newOrder(UUID buyerId, UUID courseId) {
        // Only what a visitor can see is for sale: published, not archived or suspended, publisher active.
        catalog.course(courseId);
        Course course = courses.get(courseId);
        if (!accounts.canBuy(buyerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "school accounts do not buy");
        }
        if (course.getOwnerAccountId().equals(buyerId) || access.has(buyerId, courseId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already yours");
        }
        // Their money may already be with the bank; a second payment would only add to what a person has to sort out.
        if (orders.findByBuyerAccountIdAndCourseId(buyerId, courseId).stream().map(this::payment)
                .anyMatch(p -> p == Payment.UNKNOWN || p == Payment.REVIEW)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "an earlier payment is not settled");
        }
        Quote quote = pricing.current(courseId)
                .filter(q -> q.finalPriceRial() > 0)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "not for sale yet"));
        PurchaseOrder order = orders.save(new PurchaseOrder(buyerId, course.getOwnerAccountId(), courseId, quote,
                Instant.now().plus(orderExpiry)));
        return order;
    }

    /** The sale: the course opens, the books are written and the seller's share starts its hold. */
    private void complete(PurchaseOrder order) {
        order.paid();
        access.grant(order.getBuyerAccountId(), order.getCourseId(), order.getId());
        var payees = Split.payees(order.getSellerAccountId(), order.getSellerShareRial(),
                collaborators.shares(order.getCourseId()));
        payments.recordSale(order.getId(), order.getAmountRial(), order.getPlatformShareRial(), payees);
        payees.forEach(p -> wallets.recordEarning(order.getId(), p.accountId(), p.amountRial()));
        String title = courses.find(order.getCourseId()).map(c -> c.details().title()).orElse(null);
        notifications.notify(order.getBuyerAccountId(), Kind.PURCHASE_COMPLETED, order.getCourseId(), title, null);
        payees.forEach(p -> notifications.notify(p.accountId(), Kind.SALE_MADE, order.getCourseId(), title, null));
    }

    /**
     * The buyer's browser coming back from the bank. It carries no session, and anyone can send one, so it only says
     * what to ask the bank about.
     *
     * @return the order, if the reference is one of ours
     */
    public Optional<UUID> returned(UUID attemptId, String state, String refNum, String traceNo) {
        Optional<UUID> orderId = transaction.execute(tx -> payments.find(attemptId).map(PaymentAttempt::getOrderId));
        if (orderId.isEmpty()) {
            return orderId;
        }
        boolean toVerify = transaction.execute(tx -> {
            orders.lock(orderId.get()).orElseThrow();
            PaymentAttempt attempt = attempt(attemptId);
            if (attempt.getState() == State.VERIFIED) {
                return false;
            }
            if (!"OK".equals(state) || refNum == null || refNum.isBlank() || refNum.length() > 100) {
                if (attempt.getState() == State.INITIATED || attempt.getState() == State.REDIRECTED) {
                    attempt.failed(state);
                }
                return false;
            }
            if (payments.refUsedElsewhere(refNum, attemptId)) {
                log.warn("attempt {} came back with a bank reference already used", attemptId);
                return false;
            }
            attempt.returned(refNum, traceNo == null || traceNo.length() > 100 ? null : traceNo);
            return true;
        });
        if (toVerify) {
            verify(orderId.get(), attemptId);
        }
        return orderId;
    }

    /** For the buyer, when the bank's answer never arrived. */
    public OrderView check(UUID buyerId, UUID orderId) {
        view(buyerId, orderId);
        List<UUID> open = transaction.execute(tx -> payments.of(orderId).stream()
                .filter(a -> a.getState() == State.UNRESOLVED || a.getState() == State.AWAITING_VERIFICATION)
                .map(PaymentAttempt::getId)
                .toList());
        open.forEach(attemptId -> verify(orderId, attemptId));
        return view(buyerId, orderId);
    }

    private void verify(UUID orderId, UUID attemptId) {
        String refNum = transaction.execute(tx -> attempt(attemptId).getRefNum());
        Verification answer;
        try {
            answer = payments.gateway().verify(refNum);
        } catch (GatewayException e) {
            log.warn("verify failed for attempt {}", attemptId, e);
            transaction.executeWithoutResult(tx -> {
                orders.lock(orderId).orElseThrow();
                PaymentAttempt attempt = attempt(attemptId);
                if (attempt.getState() != State.VERIFIED) {
                    attempt.unresolved(e.getMessage());
                }
            });
            return;
        }
        transaction.executeWithoutResult(tx -> apply(orderId, attemptId, refNum, answer));
    }

    /** One local transaction: attempt, order, access and ledger change together or not at all. */
    private void apply(UUID orderId, UUID attemptId, String refNum, Verification answer) {
        PurchaseOrder order = orders.lock(orderId).orElseThrow();
        orders.lockPurchase(order.getBuyerAccountId() + ":" + order.getCourseId());
        PaymentAttempt attempt = attempt(attemptId);
        // Someone else decided meanwhile, or the answer is about another reference.
        if (attempt.getState() == State.VERIFIED || !refNum.equals(attempt.getRefNum())) {
            return;
        }
        if (!answer.success() && answer.resultCode() == ALREADY_VERIFIED) {
            attempt.unresolved("verified before, amount unknown");
            return;
        }
        if (!answer.success() || (answer.resultCode() != 0 && answer.resultCode() != ALREADY_VERIFIED)) {
            attempt.refused(answer.resultCode() + " " + answer.description());
            return;
        }
        if (answer.originalAmountRial() != order.getAmountRial()) {
            log.warn("attempt {}: the bank's amount differs from the order's", attemptId);
            attempt.verified(false, Disposition.UNDECIDED);
        } else if (order.getStatus() != PurchaseOrder.Status.PENDING_PAYMENT
                || access.has(order.getBuyerAccountId(), order.getCourseId())) {
            attempt.verified(true, Disposition.DUPLICATE);
        } else if (attempt.getReturnedAt().isAfter(order.getExpiresAt())) {
            attempt.verified(true, Disposition.LATE_REVIEW);
            order.lateReview();
        } else {
            attempt.verified(true, Disposition.APPLIED);
            complete(order);
        }
    }

    /** Only the buyer sees an order. */
    public OrderView view(UUID buyerId, UUID orderId) {
        return transaction.execute(tx -> {
            PurchaseOrder order = orders.findById(orderId)
                    .filter(o -> o.getBuyerAccountId().equals(buyerId))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            String title = courses.find(order.getCourseId()).map(c -> c.details().title()).orElse("—");
            return new OrderView(order.getId(), order.getCourseId(), title, order.getAmountRial(), payment(order));
        });
    }

    private Payment payment(PurchaseOrder order) {
        if (order.getStatus() == PurchaseOrder.Status.PAID) {
            return Payment.PAID;
        }
        if (order.getStatus() == PurchaseOrder.Status.REFUNDED) {
            return Payment.REFUNDED;
        }
        List<PaymentAttempt> attempts = payments.of(order.getId());
        if (attempts.stream().anyMatch(a -> a.getDisposition() == Disposition.UNDECIDED
                || a.getDisposition() == Disposition.LATE_REVIEW || a.getDisposition() == Disposition.DUPLICATE)) {
            return Payment.REVIEW;
        }
        if (attempts.stream().anyMatch(a -> a.getState() == State.UNRESOLVED
                || a.getState() == State.AWAITING_VERIFICATION)) {
            return Payment.UNKNOWN;
        }
        return attempts.stream().allMatch(a -> a.getState() == State.FAILED
                || a.getState() == State.INITIATION_FAILED) ? Payment.FAILED : Payment.PENDING;
    }

    private PaymentAttempt attempt(UUID id) {
        return payments.find(id).orElseThrow();
    }
}
