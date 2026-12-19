package ir.msi.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "user_profile")
public class UserProfile {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    /** Set once: a freed name could be taken by someone imitating its former owner. */
    @Column(nullable = false, unique = true, updatable = false, length = 30)
    private String username;

    @Column(name = "display_name", nullable = false, length = 60)
    private String displayName;

    /** Optional artistic name; the full name is {@link #displayName}. */
    @Column(name = "stage_name", nullable = false, length = 60)
    private String stageName;

    @Column(nullable = false, length = 500)
    private String bio;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserProfile() {
    }

    public UserProfile(UUID accountId, String username, String displayName, String stageName, String bio) {
        this.accountId = accountId;
        this.username = username;
        edit(displayName, stageName, bio);
    }

    public void edit(String displayName, String stageName, String bio) {
        this.displayName = displayName;
        this.stageName = stageName;
        this.bio = bio;
        this.updatedAt = Instant.now();
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getStageName() {
        return stageName;
    }

    public String getBio() {
        return bio;
    }
}
