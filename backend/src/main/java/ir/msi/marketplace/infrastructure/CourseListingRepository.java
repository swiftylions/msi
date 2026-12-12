package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.domain.ListingStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseListingRepository extends JpaRepository<CourseListing, UUID> {

    List<CourseListing> findTop100ByStatusOrderBySubmittedAt(ListingStatus status);
}
