package ir.msi.education.infrastructure;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    Optional<Course> findByIdAndOwnerAccountId(UUID id, UUID ownerAccountId);

    /** Bumps the course version, so editing lessons conflicts with a concurrent submit. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Course> findForChangeByIdAndOwnerAccountId(UUID id, UUID ownerAccountId);

    List<Course> findTop100ByOwnerAccountIdOrderByCreatedAtDesc(UUID ownerAccountId);

    List<Course> findTop200ByOrderByCreatedAtDesc();

    /** @param pattern a lower-case LIKE pattern with '!' as the escape character */
    @Query("""
            select c from Course c
            where c.id in :ids and c.type in :types and c.level in :levels
              and (lower(c.title) like :pattern escape '!'
                   or exists (select 1 from Course x join x.topics t
                              where x = c and lower(t) like :pattern escape '!'))
            order by c.createdAt desc, c.id desc""")
    Slice<Course> search(Collection<UUID> ids, Collection<CourseType> types, Collection<CourseLevel> levels,
            String pattern, Pageable page);
}
