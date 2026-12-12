package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.domain.ListingStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CourseListingRepository extends JpaRepository<CourseListing, UUID> {

    List<CourseListing> findTop100ByStatusOrderBySubmittedAt(ListingStatus status);

    @Query("select l.courseId from CourseListing l where l.status = :status")
    List<UUID> courseIdsByStatus(ListingStatus status);

    boolean existsByCourseIdAndStatus(UUID courseId, ListingStatus status);
}
