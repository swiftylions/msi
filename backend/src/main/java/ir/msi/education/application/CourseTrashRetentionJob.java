package ir.msi.education.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs hourly and permanently removes courses that have spent 30 days in the trash. */
@Component
class CourseTrashRetentionJob {

    private final CourseTrashService trash;

    CourseTrashRetentionJob(CourseTrashService trash) {
        this.trash = trash;
    }

    @Scheduled(cron = "0 12 * * * *")
    void purgeExpiredCourses() {
        trash.purgeExpired();
    }
}
