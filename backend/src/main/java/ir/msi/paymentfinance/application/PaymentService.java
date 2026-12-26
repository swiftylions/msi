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

    /** One person's part of the seller's share of a sale. */
    public record Payee(UUID accountId, long amountRial) {
    }

    /**
     * The entries of one sale: a receipt, the site's fee and one obligation for each person who earns from it. The
     * keys make a second booking of an order impossible; the first payee (the course's owner) keeps the original key.
     */
    public void recordSale(UUID orderId, long amountRial, long platformShareRial, List<Payee> payees) {
        List<LedgerEntry> entries = new java.util.ArrayList<>();
        entries.add(new LedgerEntry(orderId, LedgerEntry.Type.SALE_RECEIPT, null, amountRial, "RECEIPT:" + orderId));
        entries.add(new LedgerEntry(orderId, LedgerEntry.Type.PLATFORM_FEE, null, platformShareRial, "FEE:" + orderId));
        for (int i = 0; i < payees.size(); i++) {
            entries.add(new LedgerEntry(orderId, LedgerEntry.Type.SELLER_OBLIGATION, payees.get(i).accountId(),
                    payees.get(i).amountRial(), "OBLIGATION:" + orderId + (i == 0 ? "" : ":" + i)));
        }
        ledger.saveAll(entries);
    }

    /** What one ledger row says, for the owner's desk. */
    public record TrailRow(String type, UUID accountId, long amountRial, java.time.Instant createdAt) {
    }

    /** @param consistent the sale's parts add up and, if refunded, each part is reversed exactly */
    public record Trail(List<TrailRow> rows, boolean consistent) {
    }

    /** Takes back each part of the sale with its own entry, copied from what was booked, never recomputed. */
    public void recordRefund(UUID orderId) {
        var booked = ledger.findByOrderIdOrderByCreatedAtAscIdAsc(orderId);
        List<LedgerEntry> reversals = new java.util.ArrayList<>();
        reversals.add(reversal(booked, orderId, LedgerEntry.Type.SALE_RECEIPT, LedgerEntry.Type.RECEIPT_REVERSAL,
                "REFUND_RECEIPT:" + orderId));
        reversals.add(reversal(booked, orderId, LedgerEntry.Type.PLATFORM_FEE, LedgerEntry.Type.FEE_REVERSAL,
                "REFUND_FEE:" + orderId));
        var obligations = of(booked, LedgerEntry.Type.SELLER_OBLIGATION);
        if (obligations.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "the sale was never booked");
        }
        for (int i = 0; i < obligations.size(); i++) {
            LedgerEntry entry = obligations.get(i);
            reversals.add(new LedgerEntry(orderId, LedgerEntry.Type.OBLIGATION_REVERSAL, entry.getAccountId(),
                    -entry.getAmountRial(), "REFUND_OBLIGATION:" + orderId + (i == 0 ? "" : ":" + i)));
        }
        ledger.saveAll(reversals);
    }

    private static LedgerEntry reversal(List<LedgerEntry> booked, UUID orderId, LedgerEntry.Type original,
            LedgerEntry.Type reversal, String key) {
        LedgerEntry entry = booked.stream().filter(e -> e.getType() == original).findFirst().orElseThrow(
                () -> new ResponseStatusException(HttpStatus.CONFLICT, "the sale was never booked"));
        return new LedgerEntry(orderId, reversal, entry.getAccountId(), -entry.getAmountRial(), key);
    }

    public Trail trail(UUID orderId) {
        var booked = ledger.findByOrderIdOrderByCreatedAtAscIdAsc(orderId);
        return new Trail(booked.stream().map(e -> new TrailRow(e.getType().name(), e.getAccountId(),
                e.getAmountRial(), e.getCreatedAt())).toList(), consistent(booked));
    }

    /**
     * One sale, one receipt, one fee and one or more obligations that add up to the rest. A refund is either absent
     * or reverses all of them, each exactly once, for the same account and the same amount. Anything else is not
     * sound.
     */
    public static boolean consistent(List<LedgerEntry> booked) {
        var receipt = of(booked, LedgerEntry.Type.SALE_RECEIPT);
        var fee = of(booked, LedgerEntry.Type.PLATFORM_FEE);
        var obligations = of(booked, LedgerEntry.Type.SELLER_OBLIGATION);
        if (receipt.size() != 1 || fee.size() != 1 || obligations.isEmpty()
                || receipt.getFirst().getAmountRial() != fee.getFirst().getAmountRial()
                        + obligations.stream().mapToLong(LedgerEntry::getAmountRial).sum()) {
            return false;
        }
        var receiptReversal = of(booked, LedgerEntry.Type.RECEIPT_REVERSAL);
        var feeReversal = of(booked, LedgerEntry.Type.FEE_REVERSAL);
        var obligationReversals = new java.util.ArrayList<>(of(booked, LedgerEntry.Type.OBLIGATION_REVERSAL));
        if (receiptReversal.isEmpty() && feeReversal.isEmpty() && obligationReversals.isEmpty()) {
            return true;
        }
        if (receiptReversal.size() != 1 || feeReversal.size() != 1
                || !reverses(receipt.getFirst(), receiptReversal.getFirst())
                || !reverses(fee.getFirst(), feeReversal.getFirst())
                || obligationReversals.size() != obligations.size()) {
            return false;
        }
        // Each obligation is taken back by exactly one entry of its own.
        for (LedgerEntry obligation : obligations) {
            var match = obligationReversals.stream().filter(r -> reverses(obligation, r)).findFirst();
            if (match.isEmpty()) {
                return false;
            }
            obligationReversals.remove(match.get());
        }
        return true;
    }

    private static List<LedgerEntry> of(List<LedgerEntry> booked, LedgerEntry.Type type) {
        return booked.stream().filter(e -> e.getType() == type).toList();
    }

    private static boolean reverses(LedgerEntry original, LedgerEntry reversal) {
        return reversal.getAmountRial() == -original.getAmountRial()
                && java.util.Objects.equals(reversal.getAccountId(), original.getAccountId());
    }

    public void recordReturn(UUID attemptId, UUID orderId, UUID buyerId, long amountRial) {
        ledger.save(new LedgerEntry(orderId, LedgerEntry.Type.REFUND_REVERSAL, buyerId, -amountRial,
                "RETURN:" + attemptId));
    }
}
