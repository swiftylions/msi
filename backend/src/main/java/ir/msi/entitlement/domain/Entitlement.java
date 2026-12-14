package ir.msi.entitlement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "entitlement", name = "entitlement")
public class Entitlement {

    public enum Source {
        ADMIN_GRANT, PURCHASE
    }

    public enum Status {
        ACTIVE, REVOKED
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, updatable = false, length = 16)
    private Source sourceType;

    @Column(name = "source_ref", nullable = false, updatable = false)
    private UUID sourceRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status;

    @Column(name = "granted_by", updatable = false)
    private UUID grantedBy;

    @Column(name = "granted_at", nullable = false, updatable = false)
    private Instant grantedAt;

    @Column(name = "revoked_by")
    private UUID revokedBy;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected Entitlement() {
    }

    public static Entitlement adminGrant(UUID accountId, UUID courseId, UUID staffId) {
        Entitlement entitlement = new Entitlement();
        entitlement.accountId = accountId;
        entitlement.courseId = courseId;
        entitlement.sourceType = Source.ADMIN_GRANT;
        entitlement.sourceRef = UUID.randomUUID();
        entitlement.status = Status.ACTIVE;
        entitlement.grantedBy = staffId;
        entitlement.grantedAt = Instant.now();
        return entitlement;
    }

    /** Bought access; the order is its source. */
    public static Entitlement purchase(UUID accountId, UUID courseId, UUID orderId) {
        Entitlement entitlement = new Entitlement();
        entitlement.accountId = accountId;
        entitlement.courseId = courseId;
        entitlement.sourceType = Source.PURCHASE;
        entitlement.sourceRef = orderId;
        entitlement.status = Status.ACTIVE;
        entitlement.grantedAt = Instant.now();
        return entitlement;
    }

    public void revoke(UUID staffId) {
        status = Status.REVOKED;
        revokedBy = staffId;
        revokedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public Source getSourceType() {
        return sourceType;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getGrantedAt() {
        return grantedAt;
    }
}
