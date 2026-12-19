package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** A list of courses. Being on one never gives access to a course. */
@Entity
@Table(schema = "marketplace", name = "playlist")
public class Playlist {

    public enum Kind {
        CUSTOM, FAVORITES, PURCHASED, UPLOADED;

        /** Uploaded courses are already public under their teacher's name; the others say something private. */
        public Visibility defaultVisibility() {
            return this == UPLOADED ? Visibility.PUBLIC : Visibility.PRIVATE;
        }
    }

    public enum Visibility {
        PRIVATE, PUBLIC
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private Kind kind;

    @Column(length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Visibility visibility;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Playlist() {
    }

    private Playlist(UUID accountId, Kind kind, String title, Visibility visibility) {
        this.accountId = accountId;
        this.kind = kind;
        this.title = title;
        this.visibility = visibility;
        this.createdAt = Instant.now();
    }

    public static Playlist custom(UUID accountId, String title, Visibility visibility) {
        return new Playlist(accountId, Kind.CUSTOM, title, visibility);
    }

    public static Playlist builtIn(UUID accountId, Kind kind) {
        return new Playlist(accountId, kind, null, kind.defaultVisibility());
    }

    public void rename(String title) {
        this.title = title;
    }

    public void show(Visibility visibility) {
        this.visibility = visibility;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public Kind getKind() {
        return kind;
    }

    public String getTitle() {
        return title;
    }

    public Visibility getVisibility() {
        return visibility;
    }
}
