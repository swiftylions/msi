package ir.msi.paymentfinance.application;

import ir.msi.paymentfinance.domain.LedgerEntry;
import ir.msi.paymentfinance.domain.PaymentAttempt;
import ir.msi.paymentfinance.domain.PaymentAttempt.Disposition;
import ir.msi.paymentfinance.domain.PaymentAttempt.State;
import ir.msi.paymentfinance.infrastructure.LedgerEntryRepository;
import ir.msi.paymentfinance.infrastructure.PaymentAttemptRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Attempts and the ledger. The order's owner (commerce) decides what a verified payment means. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class PaymentService {

    private final PaymentAttemptRepository attempts;
    private final LedgerEntryRepository ledger;
    private final Optional<PaymentGateway> gateway;

    PaymentService(PaymentAttemptRepository attempts, LedgerEntryRepository ledger, Optional<PaymentGateway> gateway) {
        this.attempts = attempts;
        this.ledger = ledger;
        this.gateway = gateway;
    }

    /** Fails while no gateway is configured, which is the default. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public PaymentGateway gateway() {
        return gateway.orElseThrow(
                () -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "payments are not switched on"));
    }

    public PaymentAttempt start(UUID orderId, long amountRial) {
        return attempts.saveAndFlush(new PaymentAttempt(orderId, gateway().name(), amountRial));
    }

    public Optional<PaymentAttempt> find(UUID attemptId) {
        return attempts.findById(attemptId);
    }

    public List<PaymentAttempt> of(UUID orderId) {
        return attempts.findByOrderIdOrderByCreatedAtAsc(orderId);
    }

    public boolean refUsedElsewhere(String refNum, UUID attemptId) {
        return attempts.existsByGatewayAndRefNumAndIdNot(gateway().name(), refNum, attemptId);
    }

    /** Payments a person has to look at. */
    public List<PaymentAttempt> needingReview() {
        return attempts.findTop200ByDispositionInOrStateOrderByCreatedAtAsc(
                List.of(Disposition.UNDECIDED, Disposition.LATE_REVIEW, Disposition.DUPLICATE), State.UNRESOLVED);
    }

    /** The three entries of one sale. The keys make a second booking of an order impossible. */
    public void recordSale(UUID orderId, long amountRial, UUID sellerId, long sellerShareRial,
            long platformShareRial) {
        ledger.saveAll(List.of(
                new LedgerEntry(orderId, LedgerEntry.Type.SALE_RECEIPT, null, amountRial, "RECEIPT:" + orderId),
                new LedgerEntry(orderId, LedgerEntry.Type.PLATFORM_FEE, null, platformShareRial, "FEE:" + orderId),
                new LedgerEntry(orderId, LedgerEntry.Type.SELLER_OBLIGATION, sellerId, sellerShareRial,
                        "OBLIGATION:" + orderId)));
    }

    public void recordRefund(UUID orderId, UUID buyerId, long amountRial) {
        ledger.save(new LedgerEntry(orderId, LedgerEntry.Type.REFUND_REVERSAL, buyerId, -amountRial,
                "REFUND:" + orderId));
    }

    public void recordReturn(UUID attemptId, UUID orderId, UUID buyerId, long amountRial) {
        ledger.save(new LedgerEntry(orderId, LedgerEntry.Type.REFUND_REVERSAL, buyerId, -amountRial,
                "RETURN:" + attemptId));
    }
}
