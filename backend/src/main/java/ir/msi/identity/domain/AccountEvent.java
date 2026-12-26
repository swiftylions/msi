package ir.msi.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** Who suspended or reactivated an account, when and why. Never updated. */
@Entity
@Table(schema = "identity", name = "account_event")
public class AccountEvent {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "actor_account_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(nullable = false, updatable = false, length = 20)
    private String action;

    @Column(updatable = false, length = 1000)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AccountEvent() {
    }

    public AccountEvent(UUID accountId, UUID actorId, AccountStatus action, String note) {
        this(accountId, actorId, action.name(), note);
    }

    public AccountEvent(UUID accountId, UUID actorId, String action, String note) {
        this.accountId = accountId;
        this.actorId = actorId;
        this.action = action;
        this.note = note;
        this.createdAt = Instant.now();
    }
}
