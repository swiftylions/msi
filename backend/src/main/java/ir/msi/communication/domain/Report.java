package ir.msi.communication.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** One person's complaint about one thing; staff decide it. */
@Entity
@Table(schema = "communication", name = "report")
public class Report {

    public enum TargetKind { PROFILE, COURSE, RATING }

    public enum Reason { SPAM, ABUSIVE, INAPPROPRIATE, COPYRIGHT, OTHER }

    public enum Status { OPEN, RESOLVED, DISMISSED }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "reporter_account_id", nullable = false, updatable = false)
    private UUID reporterAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_kind", nullable = false, updatable = false)
    private TargetKind targetKind;

    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;

    @Column(name = "target_label", nullable = false, updatable = false, length = 200)
    private String targetLabel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Reason reason;

    @Column(nullable = false, updatable = false, length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "handled_by")
    private UUID handledBy;

    @Column(name = "handled_at")
    private Instant handledAt;

    protected Report() {
    }

    public Report(UUID reporterAccountId, TargetKind targetKind, UUID targetId, String targetLabel, Reason reason,
            String note) {
        this.reporterAccountId = reporterAccountId;
        this.targetKind = targetKind;
        this.targetId = targetId;
        this.targetLabel = targetLabel.length() > 200 ? targetLabel.substring(0, 200) : targetLabel;
        this.reason = reason;
        this.note = note;
    }

    public void handle(UUID staffId, Status decision) {
        this.status = decision;
        this.handledBy = staffId;
        this.handledAt = Instant.now();
    }

    public UUID getId() { return id; }
    public TargetKind getTargetKind() { return targetKind; }
    public UUID getTargetId() { return targetId; }
    public String getTargetLabel() { return targetLabel; }
    public Reason getReason() { return reason; }
    public String getNote() { return note; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getHandledAt() { return handledAt; }
}
