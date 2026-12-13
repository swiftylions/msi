package ir.msi.education.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** Who did what to a course, when and why. Never updated. */
@Entity
@Table(schema = "education", name = "course_event")
public class CourseEvent {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    /** Null when the system did it. */
    @Column(name = "actor_account_id", updatable = false)
    private UUID actorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private CourseAction action;

    @Column(updatable = false, length = 2000)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CourseEvent() {
    }

    public CourseEvent(UUID courseId, UUID actorId, CourseAction action, String note) {
        this.courseId = courseId;
        this.actorId = actorId;
        this.action = action;
        this.note = note;
        this.createdAt = Instant.now();
    }
}
