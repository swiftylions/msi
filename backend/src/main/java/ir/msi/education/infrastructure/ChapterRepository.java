package ir.msi.education.infrastructure;

import ir.msi.education.domain.Chapter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChapterRepository extends JpaRepository<Chapter, UUID> {

    List<Chapter> findByCourseIdOrderByPosition(UUID courseId);

    Optional<Chapter> findByIdAndCourseId(UUID id, UUID courseId);
}
