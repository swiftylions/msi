package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "marketplace", name = "course_rating")
public class CourseRating {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    /** SMALLINT in the database. */
    @Column(nullable = false)
    private short rating;

    @Column(length = 2000)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    @Column(name = "removed_by")
    private UUID removedBy;

    @Column(name = "remove_reason", length = 500)
    private String removeReason;

    protected CourseRating() {
    }

    public CourseRating(UUID courseId, UUID accountId, int rating, String comment) {
        this.courseId = courseId;
        this.accountId = accountId;
        this.createdAt = Instant.now();
        change(rating, comment);
    }

    /** 1 to 5 stars; a blank comment is stored as none. */
    public void change(int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("rating must be 1 to 5");
        }
        this.rating = (short) rating;
        this.comment = comment == null || comment.isBlank() ? null : comment.strip();
        this.updatedAt = Instant.now();
    }

    public void remove(UUID staffId, String reason) {
        this.removedAt = Instant.now();
        this.removedBy = staffId;
        this.removeReason = reason == null || reason.isBlank() ? null : reason.strip();
    }

    public boolean isRemoved() {
        return removedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getRemovedAt() {
        return removedAt;
    }

    public String getRemoveReason() {
        return removeReason;
    }
}
