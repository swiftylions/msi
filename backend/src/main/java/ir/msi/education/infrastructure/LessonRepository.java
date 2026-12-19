package ir.msi.education.infrastructure;

import ir.msi.education.domain.Lesson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {

    List<Lesson> findByCourseIdOrderByPosition(UUID courseId);

    List<Lesson> findByDurationSecondsIsNullAndVideoKeyIsNotNull();

    Optional<Lesson> findByIdAndCourseId(UUID id, UUID courseId);

    @Query("select l.videoKey from Lesson l where l.courseId = :courseId and l.videoKey is not null")
    List<String> findVideoKeysByCourseId(@Param("courseId") UUID courseId);

    @Modifying
    @Query("delete from Lesson l where l.courseId = :courseId")
    void deleteAllByCourseId(@Param("courseId") UUID courseId);
}
