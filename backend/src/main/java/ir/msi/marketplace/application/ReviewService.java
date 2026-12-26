package ir.msi.marketplace.application;

import ir.msi.identity.application.FollowService;
import ir.msi.identity.application.ProfileService;
import ir.msi.communication.application.NotificationService;
import ir.msi.communication.domain.Notification.Kind;
import ir.msi.education.application.CourseService;
import ir.msi.education.application.LessonService;
import ir.msi.education.application.LessonService.ChapterInfo;
import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.marketplace.domain.CourseCorrection;
import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.domain.ListingStatus;
import ir.msi.marketplace.infrastructure.CourseCorrectionRepository;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ReviewService {

    /** @param status DRAFT, or a {@link ListingStatus} name. */
    public record CourseState(UUID id, CourseDetails details, String status, String reviewNote,
            List<Change> corrections, List<ChapterInfo> chapters, String cover, boolean everPublished,
            boolean archived, String suspensionMessage) {
    }

    public record Change(String field, String before, String after) {
    }

    /** @param siteOwner the OWNER role, the only one that may review its own courses */
    public record Reviewer(UUID id, boolean siteOwner) {
    }

    private final CourseService courses;
    private final NotificationService notifications;
    private final LessonService lessons;
    private final CourseListingRepository listings;
    private final CourseCorrectionRepository corrections;
    private final ProfileService profiles;
    private final FollowService follows;
    private final CollaboratorService collaborators;

    ReviewService(CourseService courses, LessonService lessons, CourseListingRepository listings,
            CourseCorrectionRepository corrections, ProfileService profiles, NotificationService notifications,
            FollowService follows, CollaboratorService collaborators) {
        this.collaborators = collaborators;
        this.follows = follows;
        this.profiles = profiles;
        this.notifications = notifications;
        this.courses = courses;
        this.lessons = lessons;
        this.listings = listings;
        this.corrections = corrections;
    }

    public List<CourseState> coursesOf(UUID ownerId) {
        return courses.ownedBy(ownerId).stream()
                .map(c -> state(c, listings.findById(c.getId()).orElse(null)))
                .toList();
    }

    public CourseState courseOf(UUID ownerId, UUID courseId) {
        return stateOf(courses.owned(ownerId, courseId));
    }

    /** For staff, who may open any course that is not in a trash. */
    public CourseState courseForStaff(UUID courseId) {
        return stateOf(courses.get(courseId));
    }

    private CourseState stateOf(Course course) {
        UUID courseId = course.getId();
        List<Change> changes = corrections.findByCourseIdOrderById(courseId).stream()
                .map(c -> new Change(c.getField(), c.getOldValue(), c.getNewValue()))
                .toList();
        return state(course, listings.findById(courseId).orElse(null), changes, lessons.outline(courseId));
    }

    public void submit(UUID ownerId, UUID courseId) {
        Course course = courses.owned(ownerId, courseId);
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already submitted");
        }
        if (course.details().description().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "description required");
        }
        if (course.details().tier() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "tier required");
        }
        if (course.details().topics().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "category required");
        }
        if (course.getCoverKey() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "cover required");
        }
        var content = lessons.outline(courseId).stream().flatMap(c -> c.lessons().stream()).toList();
        if (content.isEmpty() || content.stream().anyMatch(l -> l.videoName() == null)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "every lesson needs a video");
        }
        // The catalog shows the publisher's full name next to every course.
        if (profiles.byAccountIds(List.of(ownerId)).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "profile required");
        }
        if (collaborators.pending(courseId) > 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "collaborators must accept first");
        }
        listings.findById(courseId).ifPresentOrElse(
                CourseListing::resubmit,
                () -> listings.save(CourseListing.submitted(courseId)));
        course.lock();
    }

    public List<CourseState> pending() {
        return listings.findTop100ByStatusOrderBySubmittedAt(ListingStatus.PENDING).stream()
                .flatMap(l -> courses.find(l.getCourseId()).filter(c -> !c.isSuspended()).stream()
                        .map(c -> state(c, l, List.of(), lessons.outline(c.getId()))))
                .toList();
    }

    /**
     * Publishes, optionally with the reviewer's own corrections.
     *
     * @param corrected the fields as they should be published, or null to keep them
     * @param note explanation for the owner; required when anything changes
     */
    public void approve(Reviewer reviewer, UUID courseId, CourseDetails corrected, String note) {
        CourseListing listing = reviewable(reviewer, courseId);
        UUID reviewerId = reviewer.id();
        CourseDetails current = courses.get(courseId).details();
        if ((corrected == null ? current : corrected).tier() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "tier required");
        }
        if (corrected != null && !corrected.equals(current)) {
            if (note == null) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "explain the corrections");
            }
            if (corrected.description().isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "description required");
            }
            record(courseId, reviewerId, "title", current.title(), corrected.title());
            record(courseId, reviewerId, "topics", String.join("، ", current.topics()),
                    String.join("، ", corrected.topics()));
            record(courseId, reviewerId, "type", current.type().name(), corrected.type().name());
            record(courseId, reviewerId, "level", current.level().name(), corrected.level().name());
            record(courseId, reviewerId, "tier", name(current.tier()), name(corrected.tier()));
            record(courseId, reviewerId, "description", current.description(), corrected.description());
            record(courseId, reviewerId, "outcomes", lines(current.outcomes()), lines(corrected.outcomes()));
            record(courseId, reviewerId, "requirements", lines(current.requirements()),
                    lines(corrected.requirements()));
            record(courseId, reviewerId, "audience", lines(current.audience()), lines(corrected.audience()));
            courses.correct(courseId, corrected);
        }
        listing.approve(reviewerId, note);
        tell(courseId, Kind.COURSE_APPROVED, note);
        tellFollowers(courseId);
    }

    private void record(UUID courseId, UUID reviewerId, String field, String before, String after) {
        if (!before.equals(after)) {
            corrections.save(new CourseCorrection(courseId, reviewerId, field, before, after));
        }
    }

    public void requestChanges(Reviewer reviewer, UUID courseId, String note) {
        reviewable(reviewer, courseId).requestChanges(reviewer.id(), note);
        courses.get(courseId).unlock();
        tell(courseId, Kind.COURSE_CHANGES_REQUESTED, note);
    }

    /** Final. The course stays locked. */
    public void reject(Reviewer reviewer, UUID courseId, String note) {
        reviewable(reviewer, courseId).reject(reviewer.id(), note);
        tell(courseId, Kind.COURSE_REJECTED, note);
    }

    /** Tells everyone who follows the teacher that a course is out. */
    private void tellFollowers(UUID courseId) {
        Course course = courses.get(courseId);
        UUID owner = course.getOwnerAccountId();
        String name = profiles.byAccountId(owner).map(p -> p.getStageName().isBlank() ? p.getDisplayName() : p.getStageName())
                .orElse("");
        for (UUID follower : follows.followerIds(owner)) {
            notifications.notify(follower, Kind.NEW_COURSE, courseId, course.details().title(), name);
        }
    }

    /** Tells the course's owner how the review went. */
    private void tell(UUID courseId, Kind kind, String note) {
        Course course = courses.get(courseId);
        notifications.notify(course.getOwnerAccountId(), kind, courseId, course.details().title(), note);
    }

    /** A pending listing. An admin needs someone else to review their own course. */
    private CourseListing reviewable(Reviewer reviewer, UUID courseId) {
        CourseListing listing = listings.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        // Also refuses a course that is in its owner's trash.
        Course course = courses.get(courseId);
        if (course.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is suspended");
        }
        if (!reviewer.siteOwner() && course.getOwnerAccountId().equals(reviewer.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "own course");
        }
        if (listing.getStatus() != ListingStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "not pending");
        }
        return listing;
    }

    private static String lines(List<String> items) {
        return String.join("\n", items);
    }

    private static String name(Enum<?> value) {
        return value == null ? "" : value.name();
    }

    private static CourseState state(Course course, CourseListing listing) {
        return state(course, listing, List.of(), List.of());
    }

    private static CourseState state(Course course, CourseListing listing, List<Change> changes,
            List<ChapterInfo> content) {
        return new CourseState(course.getId(), course.details(),
                listing == null ? "DRAFT" : listing.getStatus().name(),
                listing == null ? null : listing.getReviewNote(), changes, content, course.coverVersion(),
                listing != null && listing.wasPublished(), course.isArchived(),
                course.isSuspended() ? Objects.toString(course.getSuspensionMessage(), "") : null);
    }
}
