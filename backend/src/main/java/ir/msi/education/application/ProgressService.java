package ir.msi.education.application;

import ir.msi.education.domain.Lesson;
import ir.msi.education.domain.LessonProgress;
import ir.msi.education.infrastructure.LessonProgressRepository;
import ir.msi.education.infrastructure.LessonRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Watch progress. Callers decide who may watch. */
@Service
@Transactional
public class ProgressService {

    private final LessonProgressRepository progress;
    private final LessonRepository lessons;
    private final int completedPercent;

    ProgressService(LessonProgressRepository progress, LessonRepository lessons,
            @Value("${msi.progress.completed-percent:90}") int completedPercent) {
        this.progress = progress;
        this.lessons = lessons;
        this.completedPercent = completedPercent;
    }

    public List<LessonProgress> of(UUID accountId, UUID courseId) {
        return progress.findByAccountIdAndCourseId(accountId, courseId);
    }

    public void record(UUID accountId, UUID courseId, UUID lessonId, int position, boolean ended) {
        Lesson lesson = lessons.findByIdAndCourseId(lessonId, courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Integer duration = lesson.getDurationSeconds();
        // One second of slack: the stored duration is whole seconds, the player's is not.
        if (position < 0 || duration != null && position > duration + 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "position outside the lesson");
        }
        boolean completed = ended || duration != null && position * 100L >= (long) duration * completedPercent;
        LessonProgress row = progress.findByAccountIdAndLessonId(accountId, lessonId)
                .orElseGet(() -> new LessonProgress(accountId, courseId, lessonId));
        row.watched(duration == null ? position : Math.min(position, duration), completed);
        progress.save(row);
    }
}
