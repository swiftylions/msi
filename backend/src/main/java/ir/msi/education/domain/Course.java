package ir.msi.education.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "education", name = "course")
@SQLRestriction("deleted_at IS NULL")
public class Course {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "owner_account_id", nullable = false, updatable = false)
    private UUID ownerAccountId;

    @Column(nullable = false, length = 120)
    private String title;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "education", name = "course_topic", joinColumns = @JoinColumn(name = "course_id"))
    @Column(name = "name", nullable = false, length = 60)
    @BatchSize(size = 100)
    private Set<String> topics = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "course_type", nullable = false, length = 16)
    private CourseType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CourseLevel level;

    @Column(nullable = false, length = 5000)
    private String description;

    /** False while under review or published, so what was reviewed is what goes out. */
    @Column(nullable = false)
    private boolean editable;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Course() {
    }

    public Course(UUID ownerAccountId, CourseDetails details) {
        this.ownerAccountId = ownerAccountId;
        this.editable = true;
        this.createdAt = Instant.now();
        apply(details);
    }

    public void apply(CourseDetails details) {
        this.title = details.title();
        this.topics.clear();
        this.topics.addAll(details.topics());
        this.type = details.type();
        this.level = details.level();
        this.description = details.description();
    }

    public void lock() {
        this.editable = false;
    }

    public void unlock() {
        this.editable = true;
    }

    public void softDelete() {
        if (deletedAt == null) {
            deletedAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() { return createdAt; }

    public UUID getOwnerAccountId() {
        return ownerAccountId;
    }

    public boolean isEditable() {
        return editable;
    }

    public CourseDetails details() {
        return new CourseDetails(title, topics.stream().sorted().toList(), type, level, description);
    }
}
