package ir.msi.marketplace.application;

import ir.msi.communication.application.NotificationService;
import ir.msi.communication.domain.Notification.Kind;
import ir.msi.education.application.CourseService;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.marketplace.domain.CourseRating;
import ir.msi.marketplace.domain.ListingStatus;
import ir.msi.marketplace.domain.RatingVote;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import ir.msi.marketplace.infrastructure.CourseRatingRepository;
import ir.msi.marketplace.infrastructure.RatingVoteRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Star ratings and comments. Only an account with access to a published course may rate it, once;
 * ADMIN and OWNER (checked in SecurityConfig for /api/admin) may remove any rating.
 */
@Service
@Transactional(readOnly = true)
public class RatingService {

    static final int PAGE_SIZE = 20;

    /**
     * Average of 1 to 5 and how many ratings it is made of. {@code score} is for ranking only: the lower end of
     * the 95% confidence range of how satisfied the raters are (0 to 1), so a course with a few 5-star ratings
     * does not beat one with many ratings and a slightly lower average.
     */
    public record Summary(double average, long count, double score) {
    }

    /** {@code own}: written by the viewer; {@code myVote}: the viewer's thumb (1 or -1), null if none. */
    public record Item(UUID id, int rating, String comment, String username, String displayName, Instant createdAt,
            long likes, long dislikes, boolean own, Integer myVote) {
    }

    public record Listing(Double average, long count, List<Item> items, boolean hasMore) {
    }

    /** {@code canRate}: the account has access to the course and it is on sale. */
    public record Mine(boolean canRate, Integer rating, String comment) {
    }

    public record StaffItem(UUID id, UUID courseId, String courseTitle, int rating, String comment, String username,
            String displayName, Instant createdAt, Instant removedAt, String removeReason) {
    }

    public record StaffListing(List<StaffItem> items, boolean hasMore) {
    }

    private static final Sort NEWEST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final CourseRatingRepository ratings;
    private final RatingVoteRepository votes;
    private final CourseListingRepository listings;
    private final CourseStudentsPort students;
    private final CourseService courses;
    private final ProfileService profiles;
    private final NotificationService notifications;

    RatingService(CourseRatingRepository ratings, RatingVoteRepository votes, CourseListingRepository listings, CourseStudentsPort students,
            CourseService courses, ProfileService profiles,
            NotificationService notifications) {
        this.ratings = ratings;
        this.votes = votes;
        this.listings = listings;
        this.students = students;
        this.courses = courses;
        this.profiles = profiles;
        this.notifications = notifications;
    }

    /** Courses without a counted rating are absent from the map. */
    public Map<UUID, Summary> summaries(Collection<UUID> courseIds) {
        Map<UUID, Summary> found = new HashMap<>();
        if (courseIds.isEmpty()) {
            return found;
        }
        for (Object[] row : ratings.summaries(courseIds)) {
            double mean = (Double) row[1];
            long count = (Long) row[2];
            found.put((UUID) row[0], new Summary(round(mean), count, satisfaction(mean, count)));
        }
        return found;
    }

    /** @param viewerId the signed-in reader, or null for a visitor */
    public Listing list(UUID courseId, int page, UUID viewerId) {
        requireOnPublicShelf(courseId);
        Summary summary = summaries(List.of(courseId)).get(courseId);
        Slice<CourseRating> slice = ratings.helpfulFirst(courseId, PageRequest.of(page, PAGE_SIZE));
        Map<UUID, UserProfile> authors = authors(slice.getContent());
        List<UUID> ids = slice.getContent().stream().map(CourseRating::getId).toList();
        Map<UUID, long[]> tally = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : votes.tally(ids)) {
                long[] counts = tally.computeIfAbsent((UUID) row[0], k -> new long[2]);
                counts[((Short) row[1]) == 1 ? 0 : 1] = (Long) row[2];
            }
        }
        Map<UUID, Integer> mine = new HashMap<>();
        if (viewerId != null && !ids.isEmpty()) {
            votes.findByAccountIdAndRatingIdIn(viewerId, ids).forEach(v -> mine.put(v.getRatingId(), v.getVote()));
        }
        List<Item> items = slice.getContent().stream().map(r -> {
            UserProfile author = authors.get(r.getAccountId());
            long[] counts = tally.getOrDefault(r.getId(), new long[2]);
            return new Item(r.getId(), r.getRating(), r.getComment(), author == null ? null : author.getUsername(),
                    author == null ? null : author.getDisplayName(), r.getCreatedAt(), counts[0], counts[1],
                    r.getAccountId().equals(viewerId), mine.get(r.getId()));
        }).toList();
        return new Listing(summary == null ? null : summary.average(), summary == null ? 0 : summary.count(), items,
                slice.hasNext());
    }

    /** Thumbs-up (1) or thumbs-down (-1) on someone else's visible rating; voting again changes the thumb. */
    @Transactional
    public void vote(UUID accountId, UUID ratingId, int vote) {
        if (vote != 1 && vote != -1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        CourseRating rating = ratings.findById(ratingId).filter(r -> !r.isRemoved())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (rating.getAccountId().equals(accountId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        RatingVote existing = votes.findByRatingIdAndAccountId(ratingId, accountId).orElse(null);
        if (existing == null) {
            votes.save(new RatingVote(ratingId, accountId, vote));
        } else {
            existing.change(vote);
        }
    }

    @Transactional
    public void unvote(UUID accountId, UUID ratingId) {
        votes.deleteByRatingIdAndAccountId(ratingId, accountId);
    }

    public Mine mine(UUID accountId, UUID courseId) {
        boolean canRate = onSale(courseId) && students.hasAccess(accountId, courseId);
        return ratings.findByCourseIdAndAccountId(courseId, accountId)
                .filter(r -> !r.isRemoved())
                .map(r -> new Mine(canRate, r.getRating(), r.getComment()))
                .orElse(new Mine(canRate, null, null));
    }

    @Transactional
    public void save(UUID accountId, UUID courseId, int stars, String comment) {
        if (!onSale(courseId) || !students.hasAccess(accountId, courseId)) {
            // Nothing is revealed about courses the account may not rate.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        CourseRating existing = ratings.findByCourseIdAndAccountId(courseId, accountId).orElse(null);
        if (existing == null) {
            ratings.save(new CourseRating(courseId, accountId, stars, comment));
            courses.find(courseId).ifPresent(c -> notifications.notify(c.getOwnerAccountId(), Kind.COURSE_RATED,
                    courseId, c.details().title(), null));
        } else if (existing.isRemoved()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        } else {
            existing.change(stars, comment);
        }
    }

    /** The author withdraws their own rating. A rating removed by staff stays removed. */
    @Transactional
    public void deleteOwn(UUID accountId, UUID courseId) {
        CourseRating existing = ratings.findByCourseIdAndAccountId(courseId, accountId)
                .filter(r -> !r.isRemoved())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ratings.delete(existing);
    }

    public StaffListing forStaff(int page) {
        Slice<CourseRating> slice = ratings.findAllBy(PageRequest.of(page, PAGE_SIZE, NEWEST));
        Map<UUID, UserProfile> authors = authors(slice.getContent());
        List<StaffItem> items = slice.getContent().stream().map(r -> {
            UserProfile author = authors.get(r.getAccountId());
            String title = courses.find(r.getCourseId()).map(c -> c.details().title()).orElse(null);
            return new StaffItem(r.getId(), r.getCourseId(), title, r.getRating(), r.getComment(),
                    author == null ? null : author.getUsername(), author == null ? null : author.getDisplayName(),
                    r.getCreatedAt(), r.getRemovedAt(), r.getRemoveReason());
        }).toList();
        return new StaffListing(items, slice.hasNext());
    }

    /** A rating that is still shown, for a report. */
    @Transactional(readOnly = true)
    public Optional<ReportTarget> ratingForReport(UUID ratingId) {
        return ratings.findById(ratingId).filter(r -> !r.isRemoved()).map(r -> {
            String text = r.getComment() == null || r.getComment().isBlank() ? "" : r.getComment().strip();
            String shown = text.length() > 120 ? text.substring(0, 120) + "…" : text;
            return new ReportTarget(r.getAccountId(), r.getRating() + "/5 " + shown);
        });
    }

    @Transactional
    public void remove(UUID staffId, UUID ratingId, String reason) {
        CourseRating rating = ratings.findById(ratingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!rating.isRemoved()) {
            rating.remove(staffId, reason);
        }
    }

    private Map<UUID, UserProfile> authors(List<CourseRating> found) {
        return profiles.byAccountIds(found.stream().map(CourseRating::getAccountId).distinct().toList()).stream()
                .collect(Collectors.toMap(UserProfile::getAccountId, Function.identity()));
    }

    /** Approved for sale (archiving ends the sale, but buyers may still rate), not suspended or in the bin. */
    private boolean onSale(UUID courseId) {
        return listings.existsByCourseIdAndStatus(courseId, ListingStatus.PUBLISHED)
                && courses.find(courseId).filter(c -> !c.isSuspended()).isPresent();
    }

    private void requireOnPublicShelf(UUID courseId) {
        boolean shown = listings.existsByCourseIdAndStatus(courseId, ListingStatus.PUBLISHED)
                && courses.find(courseId).filter(c -> c.isVisible()).isPresent();
        if (!shown) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /** Wilson lower bound; a rating of 1 counts as 0 satisfaction and 5 as full satisfaction. */
    static double satisfaction(double mean, long count) {
        double p = (mean - 1) / 4.0;
        double z = 1.96;
        double z2 = z * z;
        return (p + z2 / (2.0 * count) - z * Math.sqrt((p * (1 - p) + z2 / (4.0 * count)) / count))
                / (1 + z2 / count);
    }

    private static double round(Double average) {
        return Math.round(average * 10.0) / 10.0;
    }
}
