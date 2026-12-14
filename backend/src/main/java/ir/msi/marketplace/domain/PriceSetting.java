package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** One version of the site-wide percentages. Never updated; a change is a new row. */
@Entity
@Table(schema = "marketplace", name = "price_setting")
public class PriceSetting {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "commission_bps", nullable = false, updatable = false)
    private int commissionBps;

    @Column(name = "adjustment_bps", nullable = false, updatable = false)
    private int adjustmentBps;

    @Column(name = "changed_by", nullable = false, updatable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected PriceSetting() {
    }

    public PriceSetting(int commissionBps, int adjustmentBps, UUID changedBy) {
        this.commissionBps = commissionBps;
        this.adjustmentBps = adjustmentBps;
        this.changedBy = changedBy;
        this.changedAt = Instant.now();
    }

    public int getCommissionBps() {
        return commissionBps;
    }

    public int getAdjustmentBps() {
        return adjustmentBps;
    }
}
