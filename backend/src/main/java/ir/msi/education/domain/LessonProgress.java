package ir.msi.education.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** Where one account is in one lesson. */
@Entity
@Table(schema = "education", name = "lesson_progress")
public class LessonProgress {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Column(name = "lesson_id", nullable = false, updatable = false)
    private UUID lessonId;

    @Column(name = "last_position_seconds", nullable = false)
    private int positionSeconds;

    @Column(name = "first_started_at", nullable = false, updatable = false)
    private Instant firstStartedAt;

    @Column(name = "last_watched_at", nullable = false)
    private Instant lastWatchedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected LessonProgress() {
    }

    public LessonProgress(UUID accountId, UUID courseId, UUID lessonId) {
        this.accountId = accountId;
        this.courseId = courseId;
        this.lessonId = lessonId;
        this.firstStartedAt = Instant.now();
        this.lastWatchedAt = firstStartedAt;
    }

    /** Completion is kept even if the lesson is watched again from the start. */
    public void watched(int position, boolean completed) {
        positionSeconds = position;
        lastWatchedAt = Instant.now();
        if (completed && completedAt == null) {
            completedAt = lastWatchedAt;
        }
    }

    public UUID getLessonId() {
        return lessonId;
    }

    public int getPositionSeconds() {
        return positionSeconds;
    }

    public Instant getLastWatchedAt() {
        return lastWatchedAt;
    }

    public boolean isCompleted() {
        return completedAt != null;
    }
}
