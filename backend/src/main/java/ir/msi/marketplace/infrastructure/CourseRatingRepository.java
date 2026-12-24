package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.CourseRating;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRatingRepository extends JpaRepository<CourseRating, UUID> {

    Optional<CourseRating> findByCourseIdAndAccountId(UUID courseId, UUID accountId);

    Slice<CourseRating> findByCourseIdAndRemovedAtIsNull(UUID courseId, Pageable page);

    /** Most helpful first (thumbs-up minus thumbs-down), then newest; the page must carry no sort. */
    @Query("""
            select r from CourseRating r
            where r.courseId = :courseId and r.removedAt is null
            order by (select coalesce(sum(v.vote), 0) from RatingVote v where v.ratingId = r.id) desc,
                     r.createdAt desc, r.id desc""")
    Slice<CourseRating> helpfulFirst(@Param("courseId") UUID courseId, Pageable page);

    /** Staff view: everything, removed ones included. */
    Slice<CourseRating> findAllBy(Pageable page);

    /** Rows of course id, average stars (Double) and count (Long), removed ratings left out. */
    @Query("""
            select r.courseId, avg(r.rating), count(r) from CourseRating r
            where r.courseId in :ids and r.removedAt is null group by r.courseId""")
    List<Object[]> summaries(Collection<UUID> ids);
}
