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

    public static CourseListing restoredForChanges(UUID courseId, UUID reviewer, String note) {
        CourseListing listing = new CourseListing();
        listing.courseId = courseId;
        listing.status = ListingStatus.NEEDS_CHANGES;
        listing.reviewNote = note;
        listing.reviewerId = reviewer;
        listing.submittedAt = Instant.now();
        listing.reviewedAt = Instant.now();
        return listing;
    }

    public static CourseListing restoredRejected(UUID courseId, UUID reviewer, String note) {
        CourseListing listing = new CourseListing();
        listing.courseId = courseId;
        listing.status = ListingStatus.REJECTED;
        listing.reviewNote = note;
        listing.reviewerId = reviewer;
        listing.submittedAt = Instant.now();
        listing.reviewedAt = Instant.now();
        return listing;
    }

    public void resubmit() {
        require(ListingStatus.NEEDS_CHANGES);
        pending();
    }

    public void restoreForChanges(UUID reviewer, String note) {
        status = ListingStatus.NEEDS_CHANGES;
        reviewNote = note;
        reviewerId = reviewer;
        reviewedAt = Instant.now();
    }

    public void restoreRejected(UUID reviewer, String note) {
        status = ListingStatus.REJECTED;
        reviewNote = note;
        reviewerId = reviewer;
        reviewedAt = Instant.now();
    }

    public void approve(UUID reviewer, String note) {
        decide(ListingStatus.PUBLISHED, reviewer, note);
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
