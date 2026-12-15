package ir.msi.paymentfinance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** What happened with the bank is kept apart from what we did about it (Build Spec §5). */
@Entity
@Table(schema = "payment_finance", name = "payment_attempt")
public class PaymentAttempt {

    public enum State {
        INITIATED, REDIRECTED, AWAITING_VERIFICATION, VERIFIED, FAILED, INITIATION_FAILED, UNRESOLVED
    }

    public enum AmountCheck {
        NOT_CHECKED, MATCH, MISMATCH
    }

    public enum Disposition {
        NONE, UNDECIDED, LATE_REVIEW, APPLIED, DUPLICATE, REJECTED, RETURNED
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(nullable = false, updatable = false, length = 8)
    private String gateway;

    @Column(name = "amount_rial", nullable = false, updatable = false)
    private long amountRial;

    @Column(length = 200)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private State state = State.INITIATED;

    @Enumerated(EnumType.STRING)
    @Column(name = "amount_check", nullable = false, length = 12)
    private AmountCheck amountCheck = AmountCheck.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Disposition disposition = Disposition.NONE;

    @Column(name = "ref_num", length = 100)
    private String refNum;

    @Column(name = "trace_no", length = 100)
    private String traceNo;

    @Column(name = "gateway_note", length = 200)
    private String gatewayNote;

    /** When the buyer first came back from the bank with this reference, saying it was paid. */
    @Column(name = "returned_at")
    private Instant returnedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PaymentAttempt() {
    }

    public PaymentAttempt(UUID orderId, String gateway, long amountRial) {
        this.orderId = orderId;
        this.gateway = gateway;
        this.amountRial = amountRial;
        this.createdAt = Instant.now();
    }

    public void redirected(String token) {
        this.token = token;
        state = State.REDIRECTED;
    }

    public void initiationFailed(String note) {
        state = State.INITIATION_FAILED;
        note(note);
    }

    /** The bank's page ended without a payment. A later success for the same attempt is still verified. */
    public void failed(String note) {
        state = State.FAILED;
        note(note);
    }

    public void returned(String refNum, String traceNo) {
        // A made-up reference sent early must not make a late payment look on time.
        if (!refNum.equals(this.refNum)) {
            returnedAt = Instant.now();
        }
        this.refNum = refNum;
        this.traceNo = traceNo;
        state = State.AWAITING_VERIFICATION;
    }

    public void unresolved(String note) {
        state = State.UNRESOLVED;
        note(note);
    }

    /** The bank says no. */
    public void refused(String note) {
        state = State.FAILED;
        disposition = Disposition.REJECTED;
        note(note);
    }

    public void verified(boolean amountMatches, Disposition outcome) {
        state = State.VERIFIED;
        amountCheck = amountMatches ? AmountCheck.MATCH : AmountCheck.MISMATCH;
        disposition = outcome;
    }

    public void returned() {
        disposition = Disposition.RETURNED;
    }

    private void note(String note) {
        gatewayNote = note == null || note.length() <= 200 ? note : note.substring(0, 200);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public long getAmountRial() {
        return amountRial;
    }

    public State getState() {
        return state;
    }

    public Disposition getDisposition() {
        return disposition;
    }

    public String getRefNum() {
        return refNum;
    }

    public Instant getReturnedAt() {
        return returnedAt;
    }
}
