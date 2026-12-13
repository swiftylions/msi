package ir.msi.education.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
import java.util.List;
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

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private CourseTier tier;

    @Column(nullable = false, length = 5000)
    private String description;

    @Convert(converter = LineListConverter.class)
    @Column(name = "learning_outcomes", nullable = false, length = 2100)
    private List<String> outcomes = List.of();

    @Convert(converter = LineListConverter.class)
    @Column(nullable = false, length = 2100)
    private List<String> requirements = List.of();

    @Convert(converter = LineListConverter.class)
    @Column(name = "target_audience", nullable = false, length = 2100)
    private List<String> audience = List.of();

    @Column(name = "cover_key")
    private String coverKey;

    /** False while under review or published, so what was reviewed is what goes out. */
    @Column(nullable = false)
    private boolean editable;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by_account_id")
    private UUID deletedByAccountId;

    @Column(name = "deletion_internal_report", length = 2000)
    private String deletionInternalReport;

    @Column(name = "deletion_owner_message", length = 1000)
    private String deletionOwnerMessage;

    @Column(name = "allow_owner_edit_after_restore", nullable = false)
    private boolean ownerEditAllowedAfterRestore;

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
        this.tier = details.tier();
        this.description = details.description();
        this.outcomes = details.outcomes();
        this.requirements = details.requirements();
        this.audience = details.audience();
    }

    public void attachCover(String key) {
        this.coverKey = key;
    }

    public String getCoverKey() {
        return coverKey;
    }

    /** Changes with every new cover, so browsers do not show a cached one; null without a cover. */
    public String coverVersion() {
        return coverKey == null ? null : coverKey.substring(coverKey.lastIndexOf('/') + 1, coverKey.lastIndexOf('.'));
    }

    public void lock() {
        this.editable = false;
    }

    public void unlock() {
        this.editable = true;
    }

    public void softDelete(UUID actorId, String internalReport, String ownerMessage,
            boolean ownerEditAllowedAfterRestore) {
        if (deletedAt != null) {
            throw new IllegalStateException("course is already in trash");
        }
        deletedAt = Instant.now();
        deletedByAccountId = actorId;
        deletionInternalReport = internalReport;
        deletionOwnerMessage = ownerMessage;
        this.ownerEditAllowedAfterRestore = ownerEditAllowedAfterRestore;
    }

    public void restore() {
        if (deletedAt == null) {
            throw new IllegalStateException("course is not in trash");
        }
        deletedAt = null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerAccountId() {
        return ownerAccountId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public UUID getDeletedByAccountId() {
        return deletedByAccountId;
    }

    public String getDeletionInternalReport() {
        return deletionInternalReport;
    }

    public String getDeletionOwnerMessage() {
        return deletionOwnerMessage;
    }

    public boolean isOwnerEditAllowedAfterRestore() {
        return ownerEditAllowedAfterRestore;
    }

    public boolean isEditable() {
        return editable;
    }

    public CourseDetails details() {
        return new CourseDetails(title, topics.stream().sorted().toList(), type, level, tier, description,
                outcomes, requirements, audience);
    }
}
