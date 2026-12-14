package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.CoursePrice;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoursePriceRepository extends JpaRepository<CoursePrice, UUID> {
}
