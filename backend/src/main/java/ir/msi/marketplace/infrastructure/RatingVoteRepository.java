package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.RatingVote;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RatingVoteRepository extends JpaRepository<RatingVote, UUID> {

    Optional<RatingVote> findByRatingIdAndAccountId(UUID ratingId, UUID accountId);

    List<RatingVote> findByAccountIdAndRatingIdIn(UUID accountId, Collection<UUID> ratingIds);

    void deleteByRatingIdAndAccountId(UUID ratingId, UUID accountId);

    /** Rows of rating id, vote (Short, 1 or -1) and how many. */
    @Query("select v.ratingId, v.vote, count(v) from RatingVote v where v.ratingId in :ratingIds group by v.ratingId, v.vote")
    List<Object[]> tally(Collection<UUID> ratingIds);
}
