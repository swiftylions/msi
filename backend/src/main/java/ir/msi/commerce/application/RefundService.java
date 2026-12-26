package ir.msi.commerce.application;

import ir.msi.commerce.domain.PurchaseOrder;
import ir.msi.commerce.infrastructure.PurchaseOrderRepository;
import ir.msi.education.application.CourseService;
import ir.msi.entitlement.application.PurchaseAccess;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.paymentfinance.application.PaymentService;
import ir.msi.paymentfinance.application.WalletService;
import ir.msi.paymentfinance.application.WalletService.OpenPayout;
import ir.msi.paymentfinance.domain.PaymentAttempt;
import ir.msi.paymentfinance.domain.PaymentAttempt.Disposition;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Money going back to a buyer, and what the site owner sees of the money. Refunds are always the whole order. */
@Service
public class RefundService {

    public record SaleRow(UUID orderId, String courseTitle, String buyerPhone, long amountRial, Instant paidAt,
            boolean refunded) {
    }

    /** @param returnable whether the money can be put in the buyer's wallet from here */
    public record ReviewRow(UUID attemptId, String courseTitle, String buyerPhone, long amountRial, String reason,
            boolean returnable) {
    }

    public record PayoutRow(OpenPayout payout, String phone) {
    }

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    private final PurchaseOrderRepository orders;
    private final PaymentService payments;
    private final WalletService wallets;
    private final ir.msi.paymentfinance.application.TopupService topups;
    private final PurchaseAccess access;
    private final CourseService courses;
    private final UserAdministrationService accounts;
    private final TransactionTemplate transaction;

    RefundService(PurchaseOrderRepository orders, PaymentService payments, WalletService wallets,
            ir.msi.paymentfinance.application.TopupService topups,
            PurchaseAccess access, CourseService courses, UserAdministrationService accounts,
            PlatformTransactionManager transactions) {
        this.orders = orders;
        this.payments = payments;
        this.wallets = wallets;
        this.topups = topups;
        this.access = access;
        this.courses = courses;
        this.accounts = accounts;
        this.transaction = new TransactionTemplate(transactions);
    }

    /**
     * Ends the access, takes the sale back from the seller and fills the buyer's deposit wallet, all at once. If the
     * seller already withdrew it, their balance goes negative and later sales cover it.
     *
     * @param staffId null when the system does it
     */
    public void refund(UUID staffId, UUID orderId) {
        transaction.executeWithoutResult(tx -> {
            PurchaseOrder order = orders.lock(orderId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            if (order.getStatus() != PurchaseOrder.Status.PAID) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "not a paid order");
            }
            orders.lockPurchase(order.getBuyerAccountId() + ":" + order.getCourseId());
            access.revoke(order.getId(), staffId);
            wallets.reverseEarnings(order.getId());
            wallets.refund(order.getBuyerAccountId(), order.getId(), order.getAmountRial());
            payments.recordRefund(order.getId());
            order.refunded();
        });
    }

    /** Gives back a payment that bought nothing: the second one for a course, or one that arrived too late. */
    public void returnPayment(UUID attemptId) {
        transaction.executeWithoutResult(tx -> {
            UUID orderId = payments.find(attemptId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
                    .getOrderId();
            PurchaseOrder order = orders.lock(orderId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "nothing to return"));
            PaymentAttempt attempt = payments.find(attemptId).orElseThrow();
            if (!returnable(attempt)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "nothing to return");
            }
            wallets.returnPayment(order.getBuyerAccountId(), orderId, attemptId, attempt.getAmountRial());
            payments.recordReturn(attemptId, orderId, order.getBuyerAccountId(), attempt.getAmountRial());
            attempt.returned();
            // An order that never became a sale is closed, so the buyer may order the course again.
            if (order.getStatus() != PurchaseOrder.Status.PAID) {
                order.refunded();
            }
        });
    }

    /** A seller blocked while a sale is still held: the buyer gets the money back. */
    @Scheduled(fixedDelayString = "${msi.earnings.suspended-check:1m}")
    public void refundSuspendedSellers() {
        wallets.heldEarnings().stream()
                .filter(e -> !accounts.isActive(e.sellerId()))
                .map(e -> e.orderId())
                .distinct()
                .forEach(orderId -> {
                    try {
                        refund(null, orderId);
                    } catch (RuntimeException failure) {
                        log.warn("could not refund order {} of a suspended seller", orderId, failure);
                    }
                });
    }

    public List<SaleRow> sales() {
        return transaction.execute(tx -> {
            List<PurchaseOrder> paid = orders.findTop100ByStatusInOrderByPaidAtDesc(
                    List.of(PurchaseOrder.Status.PAID, PurchaseOrder.Status.REFUNDED));
            var phones = accounts.phones(paid.stream().map(PurchaseOrder::getBuyerAccountId).toList());
            return paid.stream()
                    .map(o -> new SaleRow(o.getId(), title(o.getCourseId()), phones.get(o.getBuyerAccountId()),
                            o.getAmountRial(), o.getPaidAt(), o.getStatus() == PurchaseOrder.Status.REFUNDED))
                    .toList();
        });
    }

    public PaymentService.Trail trail(UUID orderId) {
        return transaction.execute(tx -> {
            orders.findById(orderId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            return payments.trail(orderId);
        });
    }

    public List<ReviewRow> review() {
        return transaction.execute(tx -> payments.needingReview().stream()
                .map(a -> {
                    var order = orders.findById(a.getOrderId());
                    UUID buyer = order.map(PurchaseOrder::getBuyerAccountId)
                            .or(() -> topups.account(a.getOrderId())).orElseThrow();
                    String phone = accounts.phones(List.of(buyer)).get(buyer);
                    String reason = a.getDisposition() == Disposition.NONE ? a.getState().name()
                            : a.getDisposition().name();
                    return new ReviewRow(a.getId(), order.map(o -> title(o.getCourseId())).orElse("شارژ کیف پول"), phone, a.getAmountRial(), reason,
                            returnable(a));
                })
                .toList());
    }

    public List<PayoutRow> payouts() {
        List<OpenPayout> open = wallets.openPayouts();
        var phones = accounts.phones(open.stream().map(OpenPayout::accountId).toList());
        return open.stream().map(p -> new PayoutRow(p, phones.get(p.accountId()))).toList();
    }

    /** Only when the bank confirmed this very amount. */
    private static boolean returnable(PaymentAttempt attempt) {
        return attempt.getDisposition() == Disposition.DUPLICATE
                || attempt.getDisposition() == Disposition.LATE_REVIEW;
    }

    private String title(UUID courseId) {
        return courses.find(courseId).map(c -> c.details().title()).orElse("—");
    }
}
