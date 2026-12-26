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

@Entity
@Table(schema = "communication", name = "notification")
public class Notification {

    /** What happened. The screen turns each into a sentence. */
    public enum Kind {
        /** To the buyer: the payment went through and the course is open. */
        PURCHASE_COMPLETED,
        /** To the seller: someone bought their course. */
        SALE_MADE,
        /** To the owner: a buyer rated their course. */
        COURSE_RATED,
        COURSE_APPROVED,
        COURSE_CHANGES_REQUESTED,
        COURSE_REJECTED,
        /** To a follower: someone they follow published a course; the note is that person's name. */
        NEW_COURSE,
        /** To someone named as a collaborator: the owner of the course asks them to accept a share; the note is the owner's name. */
        COLLAB_INVITE
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Kind kind;

    @Column(name = "course_id", updatable = false)
    private UUID courseId;

    @Column(name = "course_title", length = 200, updatable = false)
    private String courseTitle;

    @Column(length = 1000, updatable = false)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(UUID accountId, Kind kind, UUID courseId, String courseTitle, String note) {
        this.accountId = accountId;
        this.kind = kind;
        this.courseId = courseId;
        this.courseTitle = courseTitle == null || courseTitle.length() <= 200 ? courseTitle : courseTitle.substring(0, 200);
        this.note = note == null || note.isBlank() ? null
                : note.length() <= 1000 ? note : note.substring(0, 1000);
        this.createdAt = Instant.now();
    }

    public void markRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public Kind getKind() {
        return kind;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public String getCourseTitle() {
        return courseTitle;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }
}
