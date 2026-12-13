package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.infrastructure.ChapterRepository;
import ir.msi.education.infrastructure.CourseRepository;
import ir.msi.education.infrastructure.LessonRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Soft deletion, restoration and retention-based permanent deletion for courses. */
@Service
public class CourseTrashService {

    public static final Duration RETENTION = Duration.ofDays(30);

    public record TrashItem(UUID id, String title, UUID ownerAccountId, Instant deletedAt,
            Instant purgeAt, int daysRemaining, String internalReport, String ownerMessage,
            boolean ownerEditAllowedAfterRestore) {
    }

    public record OwnerDeletionNotice(UUID courseId, String courseTitle, Instant deletedAt,
            Instant purgeAt, int daysRemaining, String message, boolean ownerEditAllowedAfterRestore) {
    }

    private record DeletionAssets(String coverKey, List<String> videoKeys) {
    }

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final ChapterRepository chapters;
    private final FileStorage storage;
    private final CourseListingLifecyclePort listings;
    private final TransactionTemplate transaction;

    public CourseTrashService(CourseRepository courses, LessonRepository lessons, ChapterRepository chapters,
            FileStorage storage, CourseListingLifecyclePort listings, TransactionTemplate transaction) {
        this.courses = courses;
        this.lessons = lessons;
        this.chapters = chapters;
        this.storage = storage;
        this.listings = listings;
        this.transaction = transaction;
    }

    /** Staff deletion requires two distinct explanations for internal and owner-facing use. */
    public void softDeleteByStaff(UUID actorId, UUID courseId, String internalReport,
            String ownerMessage, boolean ownerEditAllowedAfterRestore) {
        String report = required(internalReport, 2000, "internal report required");
        String message = required(ownerMessage, 1000, "owner message required");
        transaction.executeWithoutResult(status -> {
            Course course = courses.findById(courseId).orElseThrow(CourseTrashService::notFound);
            if (course.getOwnerAccountId().equals(actorId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "course owners must use their personal trash");
            }
            try {
                course.softDelete(actorId, report, message, ownerEditAllowedAfterRestore);
            } catch (IllegalStateException e) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "course is already in trash");
            }
        });
    }

    /** Owners may remove their own courses without generating a staff decision. */
    public void softDeleteOwned(UUID ownerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = courses.findByIdAndOwnerAccountId(courseId, ownerId)
                    .orElseThrow(CourseTrashService::notFound);
            try {
                course.softDelete(ownerId, "حذف به درخواست صاحب دوره",
                        "این دوره به درخواست شما به سطل زباله منتقل شده است. تا ۳۰ روز امکان بازیابی آن وجود دارد.",
                        true);
            } catch (IllegalStateException e) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "course is already in trash");
            }
        });
    }

    public List<TrashItem> trash() {
        Instant now = Instant.now();
        return courses.findDeletedCourses().stream().map(course -> {
            Instant purgeAt = course.getDeletedAt().plus(RETENTION);
            return new TrashItem(course.getId(), course.details().title(), course.getOwnerAccountId(),
                    course.getDeletedAt(), purgeAt, daysRemaining(now, purgeAt),
                    course.getDeletionInternalReport(), course.getDeletionOwnerMessage(),
                    course.isOwnerEditAllowedAfterRestore());
        }).toList();
    }

    /** A private in-app notice; the owner's account never receives internal reports. */
    public List<OwnerDeletionNotice> noticesForOwner(UUID ownerId) {
        Instant now = Instant.now();
        return courses.findDeletedByOwnerAccountId(ownerId).stream()
                .filter(course -> course.getDeletionOwnerMessage() != null)
                .map(course -> {
                    Instant purgeAt = course.getDeletedAt().plus(RETENTION);
                    return new OwnerDeletionNotice(course.getId(), course.details().title(), course.getDeletedAt(),
                            purgeAt, daysRemaining(now, purgeAt), course.getDeletionOwnerMessage(),
                            course.isOwnerEditAllowedAfterRestore());
                }).toList();
    }

    /** Only courses explicitly moved to trash by this owner appear in the personal trash. */
    public List<OwnerDeletionNotice> personalTrash(UUID ownerId) {
        return personalTrashItems(courses.findOwnerDeletedCourses(ownerId));
    }

    private List<OwnerDeletionNotice> personalTrashItems(List<Course> deletedCourses) {
        Instant now = Instant.now();
        return deletedCourses.stream().map(course -> {
            Instant purgeAt = course.getDeletedAt().plus(RETENTION);
            return new OwnerDeletionNotice(course.getId(), course.details().title(), course.getDeletedAt(),
                    purgeAt, daysRemaining(now, purgeAt), course.getDeletionOwnerMessage(),
                    course.isOwnerEditAllowedAfterRestore());
        }).toList();
    }

    /** Owners restore only their own deletions; publication and edit-lock state remain unchanged. */
    public void restoreOwned(UUID ownerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = courses.findOwnerDeletedCourse(courseId, ownerId)
                    .orElseThrow(CourseTrashService::notFound);
            ensureWithinRetention(course);
            // Keep the original CourseListing status and editable flag (including PUBLISHED).
            course.restore();
        });
    }

    public void restore(UUID reviewerId, UUID courseId) {
        transaction.executeWithoutResult(status -> {
            Course course = courses.findStaffDeletedById(courseId).orElseThrow(CourseTrashService::notFound);
            ensureWithinRetention(course);
            String ownerMessage = course.getDeletionOwnerMessage();
            boolean allowEdit = course.isOwnerEditAllowedAfterRestore();
            course.restore();
            if (allowEdit) {
                course.unlock();
                listings.restoreForChanges(courseId, reviewerId, ownerMessage);
            } else {
                course.lock();
                listings.restoreRejected(courseId, reviewerId, ownerMessage);
            }
        });
    }

    /** Physical deletion from the staff trash (OWNER authorization is enforced at the controller). */
    public void permanentlyDelete(UUID courseId) {
        DeletionAssets assets = transaction.execute(status -> {
            Course course = courses.findStaffDeletedById(courseId).orElseThrow(CourseTrashService::notFound);
            return purgeInsideTransaction(course);
        });
        deleteStoredAssets(assets);
    }

    /** A user may permanently delete only a course that they personally moved to their own trash. */
    public void permanentlyDeleteOwned(UUID ownerId, UUID courseId) {
        DeletionAssets assets = transaction.execute(status -> {
            Course course = courses.findOwnerDeletedCourse(courseId, ownerId)
                    .orElseThrow(CourseTrashService::notFound);
            return purgeInsideTransaction(course);
        });
        deleteStoredAssets(assets);
    }

    /** Scheduled retention cleanup is allowed to purge either kind of trash entry. */
    private void permanentlyDeleteExpired(UUID courseId) {
        DeletionAssets assets = transaction.execute(status -> {
            Course course = courses.findDeletedById(courseId).orElseThrow(CourseTrashService::notFound);
            return purgeInsideTransaction(course);
        });
        deleteStoredAssets(assets);
    }

    private DeletionAssets purgeInsideTransaction(Course course) {
        UUID courseId = course.getId();
        List<String> videoKeys = lessons.findVideoKeysByCourseId(courseId);
        DeletionAssets assets = new DeletionAssets(course.getCoverKey(), videoKeys);

        // The marketplace module owns listing and review history; education owns course content.
        listings.permanentlyDelete(courseId);
        lessons.deleteAllByCourseId(courseId);
        chapters.deleteAllByCourseId(courseId);
        courses.deleteTopicsByCourseId(courseId);
        courses.delete(course);
        return assets;
    }

    private void deleteStoredAssets(DeletionAssets assets) {
        if (assets == null) return;
        if (assets.coverKey() != null) storage.delete(assets.coverKey());
        assets.videoKeys().forEach(storage::delete);
    }

    private static void ensureWithinRetention(Course course) {
        Instant purgeAt = course.getDeletedAt().plus(RETENTION);
        if (!purgeAt.isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "course retention period has expired");
        }
    }

    /** Called on startup and every minute; each course is purged in its own transaction. */
    public int purgeExpired() {
        List<UUID> expired = courses.findExpiredDeletedIds(Instant.now().minus(RETENTION));
        int purged = 0;
        for (UUID id : expired) {
            try {
                permanentlyDeleteExpired(id);
                purged++;
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger(CourseTrashService.class)
                        .error("Could not permanently delete expired course {}", id, e);
            }
        }
        return purged;
    }

    private static int daysRemaining(Instant now, Instant purgeAt) {
        long millis = Math.max(0, Duration.between(now, purgeAt).toMillis());
        return (int) Math.ceil(millis / 86_400_000.0);
    }

    private static String required(String value, int max, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        String clean = value.strip();
        if (clean.length() > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "text is too long");
        }
        return clean;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
