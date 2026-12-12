package ir.msi.education.infrastructure;

import ir.msi.education.domain.Course;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    Optional<Course> findByIdAndOwnerAccountId(UUID id, UUID ownerAccountId);

    List<Course> findTop100ByOwnerAccountIdOrderByCreatedAtDesc(UUID ownerAccountId);
}
