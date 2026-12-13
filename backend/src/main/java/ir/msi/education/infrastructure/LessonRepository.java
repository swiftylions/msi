package ir.msi.education.infrastructure;

import ir.msi.education.domain.Lesson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {

    List<Lesson> findByCourseIdOrderByPosition(UUID courseId);

    List<Lesson> findByDurationSecondsIsNullAndVideoKeyIsNotNull();

    Optional<Lesson> findByIdAndCourseId(UUID id, UUID courseId);
}
