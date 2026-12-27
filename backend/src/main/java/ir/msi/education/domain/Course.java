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
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "education", name = "course")
public class Course {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "owner_account_id", nullable = false, updatable = false)
    private UUID ownerAccountId;

    /** 1, 2, 3 ... among the owner's courses; never reused, it is the course's place in its public address. */
    @Column(nullable = false, updatable = false)
    private int number;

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

    /** In the owner's trash. Only never-published courses get here. */
    @Column(name = "deleted_at")
    private Instant deletedAt;

    /** Withdrawn from sale by the owner; never purged. */
    @Column(name = "archived_at")
    private Instant archivedAt;

    /** Hidden by staff until lifted; the owner cannot change it meanwhile. */
    @Column(name = "suspended_at")
    private Instant suspendedAt;

    @Column(name = "suspension_report", length = 2000)
    private String suspensionReport;

    @Column(name = "suspension_message", length = 1000)
    private String suspensionMessage;

    protected Course() {
    }

    public Course(UUID ownerAccountId, int number, CourseDetails details) {
        this.ownerAccountId = ownerAccountId;
        this.number = number;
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

    public void trash() {
        deletedAt = Instant.now();
    }

    public void restore() {
        deletedAt = null;
    }

    public void archive() {
        archivedAt = Instant.now();
    }

    public void unarchive() {
        archivedAt = null;
    }

    public void suspend(String internalReport, String ownerMessage) {
        suspendedAt = Instant.now();
        suspensionReport = internalReport;
        suspensionMessage = ownerMessage;
    }

    public void liftSuspension() {
        suspendedAt = null;
        suspensionReport = null;
        suspensionMessage = null;
    }

    /** Whether nothing on the course itself hides it; publication and the owner's account are separate. */
    public boolean isVisible() {
        return deletedAt == null && archivedAt == null && suspendedAt == null;
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public boolean isSuspended() {
        return suspendedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public int getNumber() {
        return number;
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

    public Instant getSuspendedAt() {
        return suspendedAt;
    }

    public String getSuspensionReport() {
        return suspensionReport;
    }

    public String getSuspensionMessage() {
        return suspensionMessage;
    }

    /** A suspended course cannot be changed, whatever its review state. */
    public boolean isEditable() {
        return editable && suspendedAt == null;
    }

    public CourseDetails details() {
        return new CourseDetails(title, topics.stream().sorted().toList(), type, level, tier, description,
                outcomes, requirements, audience);
    }
}
