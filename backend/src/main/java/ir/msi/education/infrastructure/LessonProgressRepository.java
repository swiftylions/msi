package ir.msi.education.infrastructure;

import ir.msi.education.domain.LessonProgress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, UUID> {

    Optional<LessonProgress> findByAccountIdAndLessonId(UUID accountId, UUID lessonId);

    List<LessonProgress> findByAccountIdAndCourseId(UUID accountId, UUID courseId);

    void deleteByCourseId(UUID courseId);
}
