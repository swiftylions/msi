package ir.msi.education.application;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Purges expired courses on startup and every minute while the application is running. */
@Component
class CourseTrashRetentionJob {

    private final CourseLifecycleService trash;

    CourseTrashRetentionJob(CourseLifecycleService trash) {
        this.trash = trash;
    }

    @EventListener(ApplicationReadyEvent.class)
    void purgeExpiredCoursesOnStartup() {
        trash.purgeExpired();
    }

    @Scheduled(cron = "${msi.course-trash.purge-cron:0 * * * * *}")
    void purgeExpiredCourses() {
        trash.purgeExpired();
    }
}
