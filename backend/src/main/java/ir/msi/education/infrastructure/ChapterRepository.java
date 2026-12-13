package ir.msi.education.infrastructure;

import ir.msi.education.domain.Chapter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChapterRepository extends JpaRepository<Chapter, UUID> {

    List<Chapter> findByCourseIdOrderByPosition(UUID courseId);

    Optional<Chapter> findByIdAndCourseId(UUID id, UUID courseId);

    @Modifying
    @Query("delete from Chapter c where c.courseId = :courseId")
    void deleteAllByCourseId(@Param("courseId") UUID courseId);
}
