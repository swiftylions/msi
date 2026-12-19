package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseAction;
import ir.msi.education.domain.CourseEvent;
import ir.msi.education.infrastructure.ChapterRepository;
import ir.msi.education.infrastructure.CourseEventRepository;
import ir.msi.education.infrastructure.CourseRepository;
import ir.msi.education.infrastructure.LessonProgressRepository;
import ir.msi.education.infrastructure.LessonRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Taking courses out of sight, in three separate ways:
 * the owner's trash (never-published courses, purged after {@link #RETENTION}),
 * the owner's archive (published courses, kept for good) and a staff suspension.
 * None of them changes the publication state, so undoing one puts the course back as it was.
 */
@Service
public class CourseLifecycleService {

    static final Duration RETENTION = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(CourseLifecycleService.class);

    public record TrashItem(UUID courseId, String courseTitle, Instant deletedAt, Instant purgeAt,
            int daysRemaining) {
    }

    public record Suspension(UUID id, String title, UUID ownerAccountId, Instant suspendedAt, String internalReport,
            String ownerMessage, boolean everPublished) {
    }

    private record Assets(String coverKey, List<String> videoKeys) {
    }

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final ChapterRepository chapters;
    private final CourseEventRepository events;
    private final FileStorage storage;
    private final VideoFiles videos;
    private final CourseListingLifecyclePort listings;
    private final LessonProgressRepository progress;
    private final CourseSettlementPort settlement;
    private final TransactionTemplate transaction;

    CourseLifecycleService(CourseRepository courses, LessonRepository lessons, ChapterRepository chapters,
            CourseEventRepository events, FileStorage storage, VideoFiles videos, CourseListingLifecyclePort listings,
            LessonProgressRepository progress, CourseSettlementPort settlement, TransactionTemplate transaction) {
        this.courses = courses;
        this.lessons = lessons;
        this.chapters = chapters;
        this.events = events;
        this.storage = storage;
        this.videos = videos;
        this.listings = listings;
        this.progress = progress;
        this.settlement = settlement;
        this.transaction = transaction;
    }

    // ---- The owner's trash

    public void trash(UUID ownerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = ownedAndNotSuspended(ownerId, courseId);
            if (listings.wasPublished(courseId)) {
                throw conflict("a published course is archived, not deleted");
            }
            course.trash();
            record(courseId, ownerId, CourseAction.TRASHED, null);
        });
    }

    public List<TrashItem> trashOf(UUID ownerId) {
        Instant now = Instant.now();
        return courses.findByOwnerAccountIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(ownerId).stream()
                .map(course -> {
                    Instant purgeAt = course.getDeletedAt().plus(RETENTION);
                    long millis = Math.max(0, Duration.between(now, purgeAt).toMillis());
                    return new TrashItem(course.getId(), course.details().title(), course.getDeletedAt(), purgeAt,
                            (int) Math.ceil(millis / 86_400_000.0));
                })
                .toList();
    }

    public void restore(UUID ownerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = trashed(ownerId, courseId);
            if (!course.getDeletedAt().plus(RETENTION).isAfter(Instant.now())) {
                throw new ResponseStatusException(HttpStatus.GONE, "course retention period has expired");
            }
            course.restore();
            record(courseId, ownerId, CourseAction.RESTORED, null);
        });
    }

    public void deleteForever(UUID ownerId, UUID courseId) {
        discard(transaction.execute(status -> purge(trashed(ownerId, courseId), ownerId)));
    }

    /** Hourly; each course is purged in its own transaction. */
    @Scheduled(cron = "${msi.course-trash.purge-cron:0 0 * * * *}")
    public int purgeExpired() {
        int purged = 0;
        for (UUID id : courses.findExpiredTrashIds(Instant.now().minus(RETENTION))) {
            try {
                Assets assets = transaction.execute(status -> courses.findByIdAndDeletedAtIsNotNull(id)
                        .map(course -> purge(course, null))
                        .orElse(null));
                if (assets != null) {
                    discard(assets);
                    purged++;
                }
            } catch (RuntimeException e) {
                log.error("Could not permanently delete expired course {}", id, e);
            }
        }
        return purged;
    }

    // ---- The owner's archive

    public void archive(UUID ownerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = ownedAndNotSuspended(ownerId, courseId);
            if (!listings.wasPublished(courseId)) {
                throw conflict("only a published course can be archived");
            }
            if (course.isArchived()) {
                throw conflict("course is already archived");
            }
            course.archive();
            record(courseId, ownerId, CourseAction.ARCHIVED, null);
        });
    }

    public void unarchive(UUID ownerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = ownedAndNotSuspended(ownerId, courseId);
            if (!course.isArchived()) {
                throw conflict("course is not archived");
            }
            course.unarchive();
            record(courseId, ownerId, CourseAction.UNARCHIVED, null);
        });
    }

    // ---- Staff suspension

    /** The internal report is for staff; the message is what the owner reads. */
    public void suspend(UUID staffId, UUID courseId, String internalReport, String ownerMessage) {
        transaction.executeWithoutResult(status -> {
            Course course = courses.findByIdAndDeletedAtIsNull(courseId).orElseThrow(CourseLifecycleService::notFound);
            if (course.getOwnerAccountId().equals(staffId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "own course");
            }
            if (course.isSuspended()) {
                throw conflict("course is already suspended");
            }
            course.suspend(internalReport.strip(), ownerMessage.strip());
            record(courseId, staffId, CourseAction.SUSPENDED, internalReport.strip());
        });
    }

    public List<Suspension> suspensions() {
        return courses.findBySuspendedAtIsNotNullAndDeletedAtIsNullOrderBySuspendedAt().stream()
                .map(c -> new Suspension(c.getId(), c.details().title(), c.getOwnerAccountId(), c.getSuspendedAt(),
                        c.getSuspensionReport(), c.getSuspensionMessage(), listings.wasPublished(c.getId())))
                .toList();
    }

    /** Puts the course back exactly as it was. */
    public void liftSuspension(UUID staffId, boolean siteOwner, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            suspended(staffId, siteOwner, courseId).liftSuspension();
            record(courseId, staffId, CourseAction.SUSPENSION_LIFTED, null);
        });
    }

    /** Lifts the suspension, but the owner has to fix the course and have it reviewed again. */
    public void sendBack(UUID staffId, boolean siteOwner, UUID courseId, String note) {
        transaction.executeWithoutResult(status -> {
            Course course = suspended(staffId, siteOwner, courseId);
            course.liftSuspension();
            course.unlock();
            listings.sendBackForChanges(courseId, staffId, note.strip());
            record(courseId, staffId, CourseAction.SENT_BACK, note.strip());
        });
    }

    /**
     * For content that must not be kept, published and sold or not. Only the site owner gets here. Every buyer is
     * paid back first (the sale is taken from the seller), then all access ends and the rows and files go.
     */
    public void deleteSuspended(UUID staffId, UUID courseId) {
        transaction.executeWithoutResult(status -> suspended(staffId, true, courseId));
        settlement.refundBuyersAndEndAccess(staffId, courseId);
        discard(transaction.execute(status -> purge(suspended(staffId, true, courseId), staffId)));
    }

    /**
     * Same as {@link #deleteSuspended} for a course that is not suspended: whatever its state, the buyers are paid
     * back from the seller's earnings, all access ends, and course content and media are removed. Only the site
     * owner gets here.
     */
    public void deleteForGood(UUID staffId, UUID courseId) {
        transaction.executeWithoutResult(status ->
                courses.findById(courseId).orElseThrow(CourseLifecycleService::notFound));
        settlement.refundBuyersAndEndAccess(staffId, courseId);
        discard(transaction.execute(status ->
                purge(courses.findById(courseId).orElseThrow(CourseLifecycleService::notFound), staffId)));
    }

    private Course ownedAndNotSuspended(UUID ownerId, UUID courseId) {
        Course course = courses.findByIdAndOwnerAccountIdAndDeletedAtIsNull(courseId, ownerId)
                .orElseThrow(CourseLifecycleService::notFound);
        if (course.isSuspended()) {
            throw conflict("course is suspended");
        }
        return course;
    }

    private Course trashed(UUID ownerId, UUID courseId) {
        return courses.findByIdAndOwnerAccountIdAndDeletedAtIsNotNull(courseId, ownerId)
                .orElseThrow(CourseLifecycleService::notFound);
    }

    private Course suspended(UUID staffId, boolean siteOwner, UUID courseId) {
        Course course = courses.findByIdAndDeletedAtIsNull(courseId)
                .filter(Course::isSuspended)
                .orElseThrow(CourseLifecycleService::notFound);
        if (!siteOwner && course.getOwnerAccountId().equals(staffId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "own course");
        }
        return course;
    }

    private Assets purge(Course course, UUID actorId) {
        UUID courseId = course.getId();
        Assets assets = new Assets(course.getCoverKey(), lessons.findVideoKeysByCourseId(courseId));
        // The marketplace module owns listing and review history; education owns course content.
        listings.permanentlyDelete(courseId);
        progress.deleteByCourseId(courseId);
        lessons.deleteAllByCourseId(courseId);
        chapters.deleteAllByCourseId(courseId);
        courses.delete(course);
        record(courseId, actorId, CourseAction.PURGED, null);
        return assets;
    }

    /** Files go after the database commit; a failure leaves an orphan file and a log line. */
    private void discard(Assets assets) {
        if (assets.coverKey() != null) {
            storage.delete(assets.coverKey());
        }
        assets.videoKeys().forEach(videos::delete);
    }

    private void record(UUID courseId, UUID actorId, CourseAction action, String note) {
        events.save(new CourseEvent(courseId, actorId, action, note));
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
