package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "marketplace", name = "course_correction")
public class CourseCorrection {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Column(name = "reviewer_id", nullable = false, updatable = false)
    private UUID reviewerId;

    @Column(nullable = false, updatable = false, length = 20)
    private String field;

    @Column(name = "old_value", nullable = false, updatable = false, length = 5000)
    private String oldValue;

    @Column(name = "new_value", nullable = false, updatable = false, length = 5000)
    private String newValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CourseCorrection() {
    }

    public CourseCorrection(UUID courseId, UUID reviewerId, String field, String oldValue, String newValue) {
        this.courseId = courseId;
        this.reviewerId = reviewerId;
        this.field = field;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.createdAt = Instant.now();
    }

    public String getField() {
        return field;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }
}
