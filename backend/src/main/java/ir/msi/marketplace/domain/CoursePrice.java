package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** What the publisher asks for a course, before the site-wide percentages. */
@Entity
@Table(schema = "marketplace", name = "course_price")
public class CoursePrice {

    @Id
    @Column(name = "course_id")
    private UUID courseId;

    @Column(name = "base_price_rial", nullable = false)
    private long basePriceRial;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CoursePrice() {
    }

    public CoursePrice(UUID courseId, long basePriceRial) {
        this.courseId = courseId;
        change(basePriceRial);
    }

    public void change(long price) {
        basePriceRial = price;
        updatedAt = Instant.now();
    }

    public UUID getCourseId() {
        return courseId;
    }

    public long getBasePriceRial() {
        return basePriceRial;
    }
}
