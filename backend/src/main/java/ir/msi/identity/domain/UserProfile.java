package ir.msi.identity.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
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

    /** What they do, for example "mixing engineer". */
    @Column(nullable = false, length = 60)
    private String activity = "";

    /** Persian year; only shown to others when {@link #showAge} is on. */
    @Column(name = "birth_year")
    private Short birthYear;

    @Column(name = "show_age", nullable = false)
    private boolean showAge;

    @Column(name = "avatar_key", length = 200)
    private String avatarKey;

    @Column(name = "header_key", length = 200)
    private String headerKey;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "identity", name = "profile_link", joinColumns = @JoinColumn(name = "account_id"))
    @MapKeyColumn(name = "kind", length = 20)
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "url", nullable = false, length = 200)
    private Map<LinkKind, String> links = new EnumMap<>(LinkKind.class);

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

    /** Replaces the optional details. {@code links} holds only cleaned, non-empty addresses. */
    public void editDetails(String activity, Short birthYear, boolean showAge, Map<LinkKind, String> links) {
        this.activity = activity;
        this.birthYear = birthYear;
        this.showAge = showAge && birthYear != null;
        this.links.clear();
        this.links.putAll(links);
        this.updatedAt = Instant.now();
    }

    /** @return the file this replaces, to delete, or null */
    public String attachAvatar(String key) {
        String previous = avatarKey;
        avatarKey = key;
        updatedAt = Instant.now();
        return previous;
    }

    /** @return the file this replaces, to delete, or null */
    public String attachHeader(String key) {
        String previous = headerKey;
        headerKey = key;
        updatedAt = Instant.now();
        return previous;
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

    public String getActivity() {
        return activity;
    }

    public Short getBirthYear() {
        return birthYear;
    }

    public boolean isShowAge() {
        return showAge;
    }

    public String getAvatarKey() {
        return avatarKey;
    }

    public String getHeaderKey() {
        return headerKey;
    }

    public Map<LinkKind, String> getLinks() {
        return Map.copyOf(links);
    }

    public long getVersion() {
        return updatedAt.toEpochMilli();
    }
}
