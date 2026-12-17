package ir.msi.marketplace.application;

import ir.msi.education.application.CourseListingLifecyclePort;
import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.infrastructure.CourseCorrectionRepository;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import ir.msi.marketplace.infrastructure.PlaylistItemRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Marketplace owns publication state and correction history for a course. */
@Service
@Transactional
public class MarketplaceCourseListingLifecycle implements CourseListingLifecyclePort {

    private final CourseListingRepository listings;
    private final CourseCorrectionRepository corrections;
    private final PlaylistItemRepository playlistItems;

    public MarketplaceCourseListingLifecycle(CourseListingRepository listings,
            CourseCorrectionRepository corrections, PlaylistItemRepository playlistItems) {
        this.playlistItems = playlistItems;
        this.listings = listings;
        this.corrections = corrections;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean wasPublished(UUID courseId) {
        return listings.findById(courseId).map(CourseListing::wasPublished).orElse(false);
    }

    @Override
    public void sendBackForChanges(UUID courseId, UUID reviewerId, String note) {
        listings.findById(courseId).ifPresentOrElse(
                listing -> listing.sendBack(reviewerId, note),
                () -> listings.save(CourseListing.sentBack(courseId, reviewerId, note)));
    }

    @Override
    public void permanentlyDelete(UUID courseId) {
        corrections.deleteAllByCourseId(courseId);
        playlistItems.deleteAllByCourseId(courseId);
        listings.deleteById(courseId);
    }
}
