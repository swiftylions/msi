package ir.msi.paymentfinance.application;

import ir.msi.paymentfinance.domain.LedgerEntry;
import ir.msi.paymentfinance.domain.PaymentAttempt;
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

    /** The three entries of one sale. The keys make a second booking impossible. */
    public void recordSale(PaymentAttempt attempt, UUID sellerId, long sellerShareRial, long platformShareRial) {
        UUID order = attempt.getOrderId();
        ledger.saveAll(List.of(
                new LedgerEntry(order, LedgerEntry.Type.SALE_RECEIPT, null, attempt.getAmountRial(),
                        "RECEIPT:" + attempt.getId()),
                new LedgerEntry(order, LedgerEntry.Type.PLATFORM_FEE, null, platformShareRial,
                        "FEE:" + attempt.getId()),
                new LedgerEntry(order, LedgerEntry.Type.SELLER_OBLIGATION, sellerId, sellerShareRial,
                        "OBLIGATION:" + attempt.getId())));
    }
}
