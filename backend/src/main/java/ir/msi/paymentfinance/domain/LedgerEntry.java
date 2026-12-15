package ir.msi.paymentfinance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Immutable
@Table(schema = "payment_finance", name = "ledger_entry")
public class LedgerEntry {

    public enum Type {
        SALE_RECEIPT, PLATFORM_FEE, SELLER_OBLIGATION, REFUND_REVERSAL, PAYOUT,
        RECEIPT_REVERSAL, FEE_REVERSAL, OBLIGATION_REVERSAL
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "order_id")
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 24)
    private Type type;

    /** Whose money it is; null for the platform's own entries. */
    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "amount_rial", nullable = false)
    private long amountRial;

    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(UUID orderId, Type type, UUID accountId, long amountRial, String idempotencyKey) {
        this.orderId = orderId;
        this.type = type;
        this.accountId = accountId;
        this.amountRial = amountRial;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Instant.now();
    }

    public Type getType() {
        return type;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public long getAmountRial() {
        return amountRial;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
