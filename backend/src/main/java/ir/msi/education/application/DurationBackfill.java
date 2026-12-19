package ir.msi.education.application;

import ir.msi.education.infrastructure.LessonRepository;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Measures videos uploaded before lengths were stored. */
@Component
class DurationBackfill implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DurationBackfill.class);

    private final LessonRepository lessons;
    private final FileStorage storage;

    DurationBackfill(LessonRepository lessons, FileStorage storage) {
        this.lessons = lessons;
        this.storage = storage;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (var lesson : lessons.findByDurationSecondsIsNullAndVideoKeyIsNotNull()) {
            if (VideoFiles.hosted(lesson.getVideoKey())) {
                continue; // measured from the file when it was uploaded; the host has no file on our disk
            }
            try {
                Integer seconds = Mp4.durationSeconds(storage.load(lesson.getVideoKey()).getFile().toPath());
                if (seconds != null) {
                    lesson.measured(seconds);
                    lessons.save(lesson);
                }
            } catch (IOException | RuntimeException e) {
                log.warn("could not measure the video of lesson {}", lesson.getId(), e);
            }
        }
    }
}
