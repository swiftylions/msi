package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** A thumbs-up (1) or thumbs-down (-1) on someone's rating. */
@Entity
@Table(schema = "marketplace", name = "rating_vote")
public class RatingVote {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "rating_id", nullable = false, updatable = false)
    private UUID ratingId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    /** SMALLINT in the database. */
    @Column(nullable = false)
    private short vote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RatingVote() {
    }

    public RatingVote(UUID ratingId, UUID accountId, int vote) {
        this.ratingId = ratingId;
        this.accountId = accountId;
        this.createdAt = Instant.now();
        change(vote);
    }

    public void change(int vote) {
        if (vote != 1 && vote != -1) {
            throw new IllegalArgumentException("vote must be 1 or -1");
        }
        this.vote = (short) vote;
    }

    public UUID getRatingId() {
        return ratingId;
    }

    public int getVote() {
        return vote;
    }
}
