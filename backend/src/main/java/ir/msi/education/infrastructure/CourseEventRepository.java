package ir.msi.education.infrastructure;

import ir.msi.education.domain.CourseEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseEventRepository extends JpaRepository<CourseEvent, UUID> {
}
