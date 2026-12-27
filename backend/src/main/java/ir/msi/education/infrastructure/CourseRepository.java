package ir.msi.education.infrastructure;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseTier;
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
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    // Trashed courses are hidden by naming it in the query, not by a global filter.
    Optional<Course> findByIdAndDeletedAtIsNull(UUID id);

    Optional<Course> findByOwnerAccountIdAndNumberAndDeletedAtIsNull(UUID ownerAccountId, int number);

    Optional<Course> findByIdAndOwnerAccountIdAndDeletedAtIsNull(UUID id, UUID ownerAccountId);

    /** Bumps the course version, so editing lessons conflicts with a concurrent submit. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Course> findForChangeByIdAndOwnerAccountIdAndDeletedAtIsNull(UUID id, UUID ownerAccountId);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Course> findForChangeByIdAndDeletedAtIsNull(UUID id);

    List<Course> findTop100ByOwnerAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID ownerAccountId);

    List<Course> findTop200ByDeletedAtIsNullAndSuspendedAtIsNullOrderByCreatedAtDesc();

    List<Course> findBySuspendedAtIsNotNullAndDeletedAtIsNullOrderBySuspendedAt();

    Optional<Course> findByIdAndDeletedAtIsNotNull(UUID id);

    Optional<Course> findByIdAndOwnerAccountIdAndDeletedAtIsNotNull(UUID id, UUID ownerAccountId);

    List<Course> findByOwnerAccountIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID ownerAccountId);

    @Query("select c.id from Course c where c.deletedAt <= :cutoff order by c.deletedAt")
    List<UUID> findExpiredTrashIds(@Param("cutoff") Instant cutoff);

    /**
     * @param pattern a lower-case LIKE pattern with '!' as the escape character
     * @param page carries the order
     */
    @Query("""
            select c from Course c
            where c.id in :ids and c.type in :types and c.level in :levels
              and c.deletedAt is null and c.archivedAt is null and c.suspendedAt is null
              and c.ownerAccountId not in :hiddenOwners
              and (:anyTier = true or c.tier in :tiers)
              and (:anyTopic = true or exists (select 1 from Course y join y.topics u
                                               where y = c and u in :topics))
              and (select coalesce(sum(n.durationSeconds), 0L) from Lesson n where n.courseId = c.id)
                  >= :minSeconds
              and (select coalesce(sum(m.durationSeconds), 0L) from Lesson m where m.courseId = c.id)
                  < :maxSeconds
              and (lower(c.title) like :pattern escape '!'
                   or exists (select 1 from Course x join x.topics t
                              where x = c and lower(t) like :pattern escape '!'))""")
    Slice<Course> search(Collection<UUID> ids, Collection<UUID> hiddenOwners, Collection<CourseType> types,
            Collection<CourseLevel> levels, boolean anyTier, Collection<CourseTier> tiers, boolean anyTopic,
            Collection<String> topics, long minSeconds, long maxSeconds, String pattern, Pageable page);
}
