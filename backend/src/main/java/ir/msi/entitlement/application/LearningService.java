package ir.msi.entitlement.application;

import ir.msi.education.application.CourseService;
import ir.msi.education.application.CoverService;
import ir.msi.education.application.LessonService;
import ir.msi.education.application.ProgressService;
import ir.msi.education.domain.Course;
import ir.msi.education.domain.LessonProgress;
import ir.msi.entitlement.domain.Entitlement;
import ir.msi.entitlement.domain.Entitlement.Status;
import ir.msi.entitlement.infrastructure.EntitlementRepository;
import ir.msi.marketplace.application.CatalogService;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** What a person with access can watch. Every method asks {@link #accessible} first. */
@Service
public class LearningService {

    public record LearnLesson(UUID id, String title, Integer durationSeconds, int positionSeconds,
            boolean completed) {
    }

    public record LearnChapter(String title, List<LearnLesson> lessons) {
    }

    /** @param resumeLessonId the last one watched, or the first */
    public record LearnCourse(UUID id, String title, String cover, int percent, UUID resumeLessonId,
            List<LearnChapter> chapters) {
    }

    public record Owned(UUID id, String title, String cover, int percent) {
    }

    private final EntitlementRepository entitlements;
    private final CourseService courses;
    private final LessonService lessons;
    private final ProgressService progress;
    private final CoverService covers;
    private final CatalogService catalog;

    LearningService(EntitlementRepository entitlements, CourseService courses, LessonService lessons,
            ProgressService progress, CoverService covers, CatalogService catalog) {
        this.entitlements = entitlements;
        this.courses = courses;
        this.lessons = lessons;
        this.progress = progress;
        this.covers = covers;
        this.catalog = catalog;
    }

    /** Courses that cannot be watched right now are left out, not lost. */
    public List<Owned> owned(UUID accountId) {
        return entitlements.findByAccountIdAndStatusOrderByGrantedAtDesc(accountId, Status.ACTIVE).stream()
                .map(Entitlement::getCourseId)
                .flatMap(id -> watchable(id).stream())
                .map(course -> view(accountId, course))
                .map(c -> new Owned(c.id(), c.title(), c.cover(), c.percent()))
                .toList();
    }

    public LearnCourse course(UUID accountId, UUID courseId) {
        return view(accountId, accessible(accountId, courseId));
    }

    public Resource video(UUID accountId, UUID courseId, UUID lessonId) {
        accessible(accountId, courseId);
        return lessons.content(courseId, lessonId);
    }

    public Resource cover(UUID accountId, UUID courseId) {
        accessible(accountId, courseId);
        return covers.load(courseId, true, accountId, false);
    }

    public void record(UUID accountId, UUID courseId, UUID lessonId, int position, boolean ended) {
        accessible(accountId, courseId);
        progress.record(accountId, courseId, lessonId, position, ended);
    }

    /**
     * The access rule. A teacher always watches their own course, whatever its state. For everyone else it takes
     * an entitlement; archived courses stay open to their students, suspended ones do not.
     */
    private Course accessible(UUID accountId, UUID courseId) {
        Optional<Course> own = courses.find(courseId).filter(c -> c.getOwnerAccountId().equals(accountId));
        if (own.isPresent()) {
            return own.get();
        }
        if (!entitlements.existsByAccountIdAndCourseIdAndStatus(accountId, courseId, Status.ACTIVE)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return watchable(courseId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Optional<Course> watchable(UUID courseId) {
        return courses.find(courseId).filter(c -> !c.isSuspended() && catalog.isApproved(courseId));
    }

    private LearnCourse view(UUID accountId, Course course) {
        Map<UUID, LessonProgress> watched = progress.of(accountId, course.getId()).stream()
                .collect(Collectors.toMap(LessonProgress::getLessonId, Function.identity()));
        List<LearnChapter> chapters = lessons.outline(course.getId()).stream()
                .map(c -> new LearnChapter(c.title(), c.lessons().stream()
                        .filter(l -> l.videoName() != null)
                        .map(l -> {
                            LessonProgress p = watched.get(l.id());
                            return new LearnLesson(l.id(), l.title(), l.durationSeconds(),
                                    p == null ? 0 : p.getPositionSeconds(), p != null && p.isCompleted());
                        })
                        .toList()))
                .filter(c -> !c.lessons().isEmpty())
                .toList();
        List<LearnLesson> all = chapters.stream().flatMap(c -> c.lessons().stream()).toList();
        // Progress of lessons that no longer exist counts for nothing.
        UUID resume = all.stream()
                .map(l -> watched.get(l.id()))
                .filter(Objects::nonNull)
                .max(Comparator.comparing(LessonProgress::getLastWatchedAt))
                .map(LessonProgress::getLessonId)
                .orElse(all.isEmpty() ? null : all.getFirst().id());
        long done = all.stream().filter(LearnLesson::completed).count();
        return new LearnCourse(course.getId(), course.details().title(), course.coverVersion(),
                all.isEmpty() ? 0 : (int) (done * 100 / all.size()), resume, chapters);
    }
}
