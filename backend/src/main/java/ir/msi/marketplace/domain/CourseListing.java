package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** A course's way to publication. A course without a listing is a draft. */
@Entity
@Table(schema = "marketplace", name = "course_listing")
public class CourseListing {

    @Id
    @Column(name = "course_id")
    private UUID courseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ListingStatus status;

    @Column(name = "review_note", length = 1000)
    private String reviewNote;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    /** Set once; it records that the course has been public at some time. */
    @Column(name = "first_published_at")
    private Instant firstPublishedAt;

    @Version
    private Long version;

    protected CourseListing() {
    }

    public static CourseListing submitted(UUID courseId) {
        CourseListing listing = new CourseListing();
        listing.courseId = courseId;
        listing.pending();
        return listing;
    }

    /** For a course sent back to its owner before it was ever submitted. */
    public static CourseListing sentBack(UUID courseId, UUID reviewer, String note) {
        CourseListing listing = new CourseListing();
        listing.courseId = courseId;
        listing.submittedAt = Instant.now();
        listing.sendBack(reviewer, note);
        return listing;
    }

    public void resubmit() {
        require(ListingStatus.NEEDS_CHANGES);
        pending();
    }

    /** Staff may do this from any state, after a suspension. */
    public void sendBack(UUID reviewer, String note) {
        status = ListingStatus.NEEDS_CHANGES;
        reviewNote = note;
        reviewerId = reviewer;
        reviewedAt = Instant.now();
    }

    public boolean wasPublished() {
        return firstPublishedAt != null;
    }

    public void approve(UUID reviewer, String note) {
        decide(ListingStatus.PUBLISHED, reviewer, note);
        if (firstPublishedAt == null) {
            firstPublishedAt = reviewedAt;
        }
    }

    public void requestChanges(UUID reviewer, String note) {
        decide(ListingStatus.NEEDS_CHANGES, reviewer, note);
    }

    public void reject(UUID reviewer, String note) {
        decide(ListingStatus.REJECTED, reviewer, note);
    }

    private void pending() {
        status = ListingStatus.PENDING;
        reviewNote = null;
        reviewerId = null;
        reviewedAt = null;
        submittedAt = Instant.now();
    }

    private void decide(ListingStatus decision, UUID reviewer, String note) {
        require(ListingStatus.PENDING);
        status = decision;
        reviewNote = note;
        reviewerId = reviewer;
        reviewedAt = Instant.now();
    }

    private void require(ListingStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("listing is " + status);
        }
    }

    public UUID getCourseId() {
        return courseId;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewNote() {
        return reviewNote;
    }
}
