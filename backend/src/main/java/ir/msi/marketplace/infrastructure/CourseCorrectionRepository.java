package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.CourseCorrection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseCorrectionRepository extends JpaRepository<CourseCorrection, UUID> {

    List<CourseCorrection> findByCourseIdOrderById(UUID courseId);
}
