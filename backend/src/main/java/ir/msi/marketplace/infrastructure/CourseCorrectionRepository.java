package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.CourseCorrection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseCorrectionRepository extends JpaRepository<CourseCorrection, UUID> {

    List<CourseCorrection> findByCourseIdOrderById(UUID courseId);

    @Modifying
    @Query("delete from CourseCorrection c where c.courseId = :courseId")
    void deleteAllByCourseId(@Param("courseId") UUID courseId);
}
