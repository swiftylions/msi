package ir.msi.commerce.domain;

import ir.msi.marketplace.domain.Quote;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** One course, at the price of the moment it was ordered. That price never changes (docs/adr/0002). */
@Entity
@Table(schema = "commerce", name = "purchase_order")
public class PurchaseOrder {

    public enum Status {
        PENDING_PAYMENT, PAID, EXPIRED, CANCELLED, LATE_PAYMENT_REVIEW, REFUNDED
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "buyer_account_id", nullable = false, updatable = false)
    private UUID buyerAccountId;

    @Column(name = "seller_account_id", nullable = false, updatable = false)
    private UUID sellerAccountId;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Column(name = "base_price_rial", nullable = false, updatable = false)
    private long basePriceRial;

    @Column(name = "adjustment_bps", nullable = false, updatable = false)
    private int adjustmentBps;

    @Column(name = "commission_bps", nullable = false, updatable = false)
    private int commissionBps;

    @Column(name = "seller_share_rial", nullable = false, updatable = false)
    private long sellerShareRial;

    @Column(name = "platform_share_rial", nullable = false, updatable = false)
    private long platformShareRial;

    @Column(name = "amount_rial", nullable = false, updatable = false)
    private long amountRial;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected PurchaseOrder() {
    }

    public PurchaseOrder(UUID buyerAccountId, UUID sellerAccountId, UUID courseId, Quote quote, Instant expiresAt) {
        this.buyerAccountId = buyerAccountId;
        this.sellerAccountId = sellerAccountId;
        this.courseId = courseId;
        this.basePriceRial = quote.basePriceRial();
        this.adjustmentBps = quote.adjustmentBps();
        this.commissionBps = quote.commissionBps();
        this.sellerShareRial = quote.sellerShareRial();
        this.platformShareRial = quote.platformShareRial();
        this.amountRial = quote.finalPriceRial();
        this.status = Status.PENDING_PAYMENT;
        this.createdAt = Instant.now();
        this.expiresAt = expiresAt;
    }

    public void paid() {
        status = Status.PAID;
        paidAt = Instant.now();
    }

    public void refunded() {
        status = Status.REFUNDED;
    }

    public void lateReview() {
        status = Status.LATE_PAYMENT_REVIEW;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBuyerAccountId() {
        return buyerAccountId;
    }

    public UUID getSellerAccountId() {
        return sellerAccountId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public long getSellerShareRial() {
        return sellerShareRial;
    }

    public long getPlatformShareRial() {
        return platformShareRial;
    }

    public long getAmountRial() {
        return amountRial;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
