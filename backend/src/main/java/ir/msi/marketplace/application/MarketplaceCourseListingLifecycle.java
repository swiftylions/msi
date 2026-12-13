package ir.msi.marketplace.application;

import ir.msi.education.application.CourseListingLifecyclePort;
import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.infrastructure.CourseCorrectionRepository;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Marketplace owns publication state and correction history for a course. */
@Service
@Transactional
public class MarketplaceCourseListingLifecycle implements CourseListingLifecyclePort {

    private final CourseListingRepository listings;
    private final CourseCorrectionRepository corrections;

    public MarketplaceCourseListingLifecycle(CourseListingRepository listings,
            CourseCorrectionRepository corrections) {
        this.listings = listings;
        this.corrections = corrections;
    }

    @Override
    public void restoreForChanges(UUID courseId, UUID reviewerId, String ownerMessage) {
        CourseListing listing = listings.findById(courseId).orElse(null);
        if (listing == null) {
            listings.save(CourseListing.restoredForChanges(courseId, reviewerId, ownerMessage));
        } else {
            listing.restoreForChanges(reviewerId, ownerMessage);
        }
    }

    @Override
    public void restoreRejected(UUID courseId, UUID reviewerId, String ownerMessage) {
        CourseListing listing = listings.findById(courseId).orElse(null);
        if (listing == null) {
            listings.save(CourseListing.restoredRejected(courseId, reviewerId, ownerMessage));
        } else {
            listing.restoreRejected(reviewerId, ownerMessage);
        }
    }

    @Override
    public void permanentlyDelete(UUID courseId) {
        corrections.deleteAllByCourseId(courseId);
        listings.deleteById(courseId);
    }
}
