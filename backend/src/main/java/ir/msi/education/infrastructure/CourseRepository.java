package ir.msi.education.infrastructure;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    Optional<Course> findByIdAndOwnerAccountId(UUID id, UUID ownerAccountId);

    /** Bumps the course version, so editing lessons conflicts with a concurrent submit. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Course> findForChangeByIdAndOwnerAccountId(UUID id, UUID ownerAccountId);

    List<Course> findTop100ByOwnerAccountIdOrderByCreatedAtDesc(UUID ownerAccountId);

    List<Course> findTop200ByOrderByCreatedAtDesc();

    // Native queries intentionally bypass @SQLRestriction so staff can manage the trash.
    @Query(value = "SELECT * FROM education.course WHERE id = :id AND deleted_at IS NOT NULL",
            nativeQuery = true)
    Optional<Course> findDeletedById(@Param("id") UUID id);

    /** Staff-only restore and permanent deletion cannot act on a personal-trash entry. */
    @Query(value = """
            SELECT * FROM education.course
            WHERE id = :id
              AND deleted_at IS NOT NULL
              AND deleted_by_account_id IS DISTINCT FROM owner_account_id
            """, nativeQuery = true)
    Optional<Course> findStaffDeletedById(@Param("id") UUID id);

    /** The staff trash excludes courses their owners moved to personal trash. */
    @Query(value = """
            SELECT * FROM education.course
            WHERE deleted_at IS NOT NULL
              AND deleted_by_account_id IS DISTINCT FROM owner_account_id
            ORDER BY deleted_at ASC
            """, nativeQuery = true)
    List<Course> findDeletedCourses();

    @Query(value = """
            SELECT * FROM education.course
            WHERE owner_account_id = :ownerId
              AND deleted_at IS NOT NULL
              AND deleted_by_account_id IS DISTINCT FROM :ownerId
            ORDER BY deleted_at DESC
            """, nativeQuery = true)
    List<Course> findDeletedByOwnerAccountId(@Param("ownerId") UUID ownerId);

    /** Personal trash contains only courses deleted by their own owner. */
    @Query(value = """
            SELECT * FROM education.course
            WHERE id = :courseId
              AND owner_account_id = :ownerId
              AND deleted_by_account_id = :ownerId
              AND deleted_at IS NOT NULL
            """, nativeQuery = true)
    Optional<Course> findOwnerDeletedCourse(@Param("courseId") UUID courseId,
            @Param("ownerId") UUID ownerId);

    @Query(value = """
            SELECT * FROM education.course
            WHERE owner_account_id = :ownerId
              AND deleted_by_account_id = :ownerId
              AND deleted_at IS NOT NULL
            ORDER BY deleted_at DESC
            """, nativeQuery = true)
    List<Course> findOwnerDeletedCourses(@Param("ownerId") UUID ownerId);

    @Query(value = "SELECT id FROM education.course WHERE deleted_at <= :cutoff ORDER BY deleted_at ASC",
            nativeQuery = true)
    List<UUID> findExpiredDeletedIds(@Param("cutoff") Instant cutoff);

    @Modifying
    @Query(value = "DELETE FROM education.course_topic WHERE course_id = :courseId", nativeQuery = true)
    void deleteTopicsByCourseId(@Param("courseId") UUID courseId);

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
