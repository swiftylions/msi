package ir.msi.marketplace.application;

import ir.msi.education.application.CourseSearch;
import ir.msi.education.application.CourseService;
import ir.msi.education.application.CoverService;
import ir.msi.education.application.LessonService;
import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.domain.ListingStatus;
import ir.msi.marketplace.domain.Playlist;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import ir.msi.marketplace.infrastructure.PlaylistItemRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import ir.msi.education.application.Playback;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** What anyone may see: published courses only, and nothing internal about them. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    public record Instructor(String username, String displayName) {
    }

    public record PublicLesson(UUID id, String title, Integer durationSeconds, boolean preview) {
    }

    public record PublicChapter(String title, List<PublicLesson> lessons) {
    }

    /**
     * Chapters and the publication date are filled in for a single course, not for search results.
     *
     * @param priceRial today's final price; null while the course cannot be priced
     * @param ratingAverage average stars (1 to 5), null while nobody has rated
     * @param students people who bought the course and still have access
     * @param favorites favorites lists the course is in
     */
    public record PublicCourse(UUID id, int number, CourseDetails details, Instructor instructor, List<PublicChapter> chapters,
            String cover, Instant publishedAt, Long priceRial, Double ratingAverage, long ratingCount, long students, long favorites) {
    }

    public record Results(List<PublicCourse> items, boolean hasMore) {
    }

    private final CourseService courses;
    private final UserAdministrationService accounts;
    private final LessonService lessons;
    private final ProfileService profiles;
    private final CourseListingRepository listings;
    private final CoverService covers;
    private final PricingService pricing;
    private final RatingService ratings;
    private final CourseStudentsPort students;
    private final PlaylistItemRepository playlistItems;
    private final CollaboratorService collaborators;

    CatalogService(CourseService courses, LessonService lessons, ProfileService profiles, CourseListingRepository listings,
            CoverService covers, UserAdministrationService accounts, PricingService pricing, RatingService ratings,
            CourseStudentsPort students, PlaylistItemRepository playlistItems, CollaboratorService collaborators) {
        this.collaborators = collaborators;
        this.playlistItems = playlistItems;
        this.pricing = pricing;
        this.ratings = ratings;
        this.students = students;
        this.accounts = accounts;
        this.courses = courses;
        this.lessons = lessons;
        this.profiles = profiles;
        this.listings = listings;
        this.covers = covers;
    }

    public Results search(CourseSearch wanted, int page) {
        if (wanted.order().isRanked()) {
            return ranked(wanted, page);
        }
        var slice = courses.search(listings.courseIdsByStatus(ListingStatus.PUBLISHED), accounts.suspendedIds(), wanted,
                page);
        return new Results(present(slice.getContent()), slice.hasNext());
    }

    /** What a visitor sees on a person's page: the published, visible courses they own or share, newest first. */
    public List<PublicCourse> byOwner(UUID ownerId) {
        var wanted = new CourseSearch("", null, null, List.of(), List.of(), null);
        Set<UUID> shared = collaborators.courseIdsOf(ownerId);
        List<Course> mine = courses.searchAll(listings.courseIdsByStatus(ListingStatus.PUBLISHED), accounts.suspendedIds(), wanted)
                .stream().filter(c -> c.getOwnerAccountId().equals(ownerId) || shared.contains(c.getId())).toList();
        return present(mine);
    }

    /** Popularity and rating live in other tables, so rank everything that matches here and cut the page. */
    private Results ranked(CourseSearch wanted, int page) {
        List<UUID> shelf = listings.courseIdsByStatus(ListingStatus.PUBLISHED);
        List<Course> all = courses.searchAll(shelf, accounts.suspendedIds(), wanted);
        List<UUID> ids = all.stream().map(Course::getId).toList();
        Comparator<Course> order;
        if (wanted.order() == CourseSearch.Order.POPULAR) {
            Map<UUID, Long> bought = students.studentCounts(ids);
            order = Comparator.comparingLong((Course c) -> bought.getOrDefault(c.getId(), 0L)).reversed();
        } else if (wanted.order() == CourseSearch.Order.PRICE_ASC || wanted.order() == CourseSearch.Order.PRICE_DESC) {
            Map<UUID, Long> prices = pricing.finalPrices(ids);
            boolean cheapestFirst = wanted.order() == CourseSearch.Order.PRICE_ASC;
            // No price yet (not for sale): last in both directions.
            order = Comparator.comparing((Course c) -> prices.get(c.getId()) == null)
                    .thenComparing((Course c) -> {
                        Long price = prices.get(c.getId());
                        return price == null ? 0L : cheapestFirst ? price : -price;
                    });
        } else if (wanted.order() == CourseSearch.Order.MOST_LOVED) {
            Map<UUID, Long> hearts = favoriteCounts(ids);
            order = Comparator.comparingLong((Course c) -> hearts.getOrDefault(c.getId(), 0L)).reversed();
        } else {
            Map<UUID, RatingService.Summary> sums = ratings.summaries(ids);
            order = Comparator.comparingDouble((Course c) -> sums.containsKey(c.getId())
                    ? sums.get(c.getId()).score() : -1.0).reversed()
                    .thenComparing(Comparator.comparingLong((Course c) -> sums.containsKey(c.getId())
                            ? sums.get(c.getId()).count() : 0L).reversed());
        }
        // The list is newest first and the sort is stable, so ties stay newest first.
        List<Course> sorted = all.stream().sorted(order).toList();
        int from = Math.min(page * CourseService.PAGE_SIZE, sorted.size());
        int to = Math.min(from + CourseService.PAGE_SIZE, sorted.size());
        return new Results(present(sorted.subList(from, to)), to < sorted.size());
    }

    private Map<UUID, Long> favoriteCounts(List<UUID> ids) {
        Map<UUID, Long> counts = new java.util.HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : playlistItems.countByKind(ids, Playlist.Kind.FAVORITES)) {
                counts.put((UUID) row[0], (Long) row[1]);
            }
        }
        return counts;
    }

    /** The publicly visible ones among these courses, in the given order. */
    public List<PublicCourse> publicCourses(List<UUID> ids) {
        Set<UUID> published = new HashSet<>(listings.courseIdsByStatus(ListingStatus.PUBLISHED));
        return present(ids.stream().filter(published::contains).flatMap(id -> visible(id).stream()).toList());
    }

    /** The id behind /username/courses/number, for a course on the public shelf only; anything else is "not found". */
    public UUID idOf(String username, int number) {
        UserProfile owner = profiles.byUsername(username).orElseThrow(CatalogService::notFound);
        Course course = courses.findByNumber(owner.getAccountId(), number).orElseThrow(CatalogService::notFound);
        published(course.getId());
        visible(course.getId()).orElseThrow(CatalogService::notFound);
        return course.getId();
    }

    public PublicCourse course(UUID id) {
        CourseListing listing = published(id);
        PublicCourse found = present(List.of(visible(id).orElseThrow(CatalogService::notFound))).getFirst();
        // No file names or sizes; only preview lessons can be watched without buying.
        List<PublicChapter> chapters = lessons.outline(id).stream()
                .filter(c -> !c.lessons().isEmpty())
                .map(c -> new PublicChapter(c.title(), c.lessons().stream()
                        .map(l -> new PublicLesson(l.id(), l.title(), l.durationSeconds(), l.preview()))
                        .toList()))
                .toList();
        return new PublicCourse(found.id(), found.number(), found.details(), found.instructor(), chapters, found.cover(),
                listing.getReviewedAt(), found.priceRial(), found.ratingAverage(), found.ratingCount(),
                found.students(), found.favorites());
    }

    public Playback preview(UUID courseId, UUID lessonId) {
        published(courseId);
        visible(courseId).orElseThrow(CatalogService::notFound);
        return lessons.preview(courseId, lessonId);
    }

    /** Approved for sale, whether or not the owner has since archived it. */
    public boolean isApproved(UUID courseId) {
        return listings.existsByCourseIdAndStatus(courseId, ListingStatus.PUBLISHED);
    }

    /** A course on the public shelf, for a report. */
    public Optional<ReportTarget> courseForReport(UUID courseId) {
        return isApproved(courseId)
                ? visible(courseId).map(c -> new ReportTarget(c.getOwnerAccountId(), c.details().title()))
                : Optional.empty();
    }

    private CourseListing published(UUID courseId) {
        return listings.findById(courseId)
                .filter(l -> l.getStatus() == ListingStatus.PUBLISHED)
                .orElseThrow(CatalogService::notFound);
    }

    /** The one rule for a single course, next to publication; the search query states the same. */
    private Optional<Course> visible(UUID courseId) {
        return courses.find(courseId)
                .filter(c -> c.isVisible() && accounts.isActive(c.getOwnerAccountId()));
    }

    public Resource cover(UUID courseId, UUID accountId, boolean reviewer) {
        boolean published = listings.existsByCourseIdAndStatus(courseId, ListingStatus.PUBLISHED)
                && visible(courseId).isPresent();
        return covers.load(courseId, published, accountId, reviewer);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private List<PublicCourse> present(List<Course> found) {
        Map<UUID, UserProfile> owners = profiles
                .byAccountIds(found.stream().map(Course::getOwnerAccountId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(UserProfile::getAccountId, Function.identity()));
        List<UUID> ids = found.stream().map(Course::getId).toList();
        Map<UUID, Long> prices = pricing.finalPrices(ids);
        Map<UUID, RatingService.Summary> sums = ratings.summaries(ids);
        Map<UUID, Long> bought = students.studentCounts(ids);
        Map<UUID, Long> hearts = favoriteCounts(ids);
        return found.stream().map(course -> {
            UserProfile owner = owners.get(course.getOwnerAccountId());
            RatingService.Summary sum = sums.get(course.getId());
            return new PublicCourse(course.getId(), course.getNumber(), course.details(),
                    owner == null ? null : new Instructor(owner.getUsername(), owner.getDisplayName()), List.of(),
                    course.coverVersion(), null, prices.get(course.getId()), sum == null ? null : sum.average(),
                    sum == null ? 0 : sum.count(), bought.getOrDefault(course.getId(), 0L),
                    hearts.getOrDefault(course.getId(), 0L));
        }).toList();
    }
}
