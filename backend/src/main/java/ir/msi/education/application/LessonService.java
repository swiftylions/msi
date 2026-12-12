package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.Lesson;
import ir.msi.education.domain.PersianText;
import ir.msi.education.infrastructure.CourseRepository;
import ir.msi.education.infrastructure.LessonRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LessonService {

    static final int MAX_LESSONS = 300;

    public record LessonInfo(UUID id, String title, String videoName, Long videoBytes) {
    }

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final FileStorage storage;
    private final TransactionTemplate transaction;
    private final long maxVideoBytes;

    LessonService(CourseRepository courses, LessonRepository lessons, FileStorage storage,
            TransactionTemplate transaction, @Value("${msi.storage.max-video-size}") DataSize maxVideoSize) {
        this.courses = courses;
        this.lessons = lessons;
        this.storage = storage;
        this.transaction = transaction;
        this.maxVideoBytes = maxVideoSize.toBytes();
    }

    public List<LessonInfo> of(UUID courseId) {
        return lessons.findByCourseIdOrderByPosition(courseId).stream()
                .map(l -> new LessonInfo(l.getId(), l.getTitle(), l.getVideoName(), l.getVideoBytes()))
                .toList();
    }

    public UUID add(UUID ownerId, UUID courseId, String title) {
        return transaction.execute(status -> {
            changeable(ownerId, courseId);
            List<Lesson> existing = lessons.findByCourseIdOrderByPosition(courseId);
            if (existing.size() >= MAX_LESSONS) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "too many lessons");
            }
            int position = existing.isEmpty() ? 1 : existing.getLast().getPosition() + 1;
            return lessons.save(new Lesson(courseId, PersianText.normalize(title.strip()), position)).getId();
        });
    }

    public void rename(UUID ownerId, UUID courseId, UUID lessonId, String title) {
        transaction.executeWithoutResult(status -> {
            changeable(ownerId, courseId);
            lesson(courseId, lessonId).rename(PersianText.normalize(title.strip()));
        });
    }

    /** @param order every lesson of the course, once each, in the new order */
    public void reorder(UUID ownerId, UUID courseId, List<UUID> order) {
        transaction.executeWithoutResult(status -> {
            changeable(ownerId, courseId);
            Map<UUID, Lesson> byId = lessons.findByCourseIdOrderByPosition(courseId).stream()
                    .collect(Collectors.toMap(Lesson::getId, Function.identity()));
            if (order.size() != byId.size() || !byId.keySet().equals(new HashSet<>(order))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "order must list every lesson");
            }
            for (int i = 0; i < order.size(); i++) {
                byId.get(order.get(i)).moveTo(i + 1);
            }
        });
    }

    public void remove(UUID ownerId, UUID courseId, UUID lessonId) {
        String oldKey = transaction.execute(status -> {
            changeable(ownerId, courseId);
            Lesson lesson = lesson(courseId, lessonId);
            lessons.delete(lesson);
            return lesson.getVideoKey();
        });
        if (oldKey != null) {
            storage.delete(oldKey);
        }
    }

    /** The upload is received outside any transaction; it can take minutes. */
    public void upload(UUID ownerId, UUID courseId, UUID lessonId, String fileName, InputStream body)
            throws IOException {
        // Refuse before accepting the bytes.
        transaction.executeWithoutResult(status -> {
            editable(courses.findByIdAndOwnerAccountId(courseId, ownerId)
                    .orElseThrow(LessonService::notFound));
            lesson(courseId, lessonId);
        });
        Path received = storage.receive(body, maxVideoBytes);
        String key = "users/%s/courses/%s/videos/%s.mp4".formatted(ownerId, courseId, UUID.randomUUID());
        try {
            requireMp4(received);
            long size = Files.size(received);
            storage.store(received, key);
            String oldKey = transaction.execute(status -> {
                changeable(ownerId, courseId);
                Lesson lesson = lesson(courseId, lessonId);
                String previous = lesson.getVideoKey();
                lesson.attachVideo(key, displayName(fileName), size);
                return previous;
            });
            if (oldKey != null) {
                storage.delete(oldKey);
            }
        } catch (IOException | RuntimeException e) {
            storage.delete(key);
            throw e;
        } finally {
            storage.discard(received);
        }
    }

    /** The owner may always watch; a reviewer only what has been submitted. */
    public Resource video(UUID accountId, boolean reviewer, UUID lessonId) {
        Lesson lesson = lessons.findById(lessonId).orElseThrow(LessonService::notFound);
        Course course = courses.findById(lesson.getCourseId()).orElseThrow(LessonService::notFound);
        boolean allowed = course.getOwnerAccountId().equals(accountId) || (reviewer && !course.isEditable());
        if (!allowed || lesson.getVideoKey() == null) {
            throw notFound();
        }
        return storage.load(lesson.getVideoKey());
    }

    private void changeable(UUID ownerId, UUID courseId) {
        editable(courses.findForChangeByIdAndOwnerAccountId(courseId, ownerId)
                .orElseThrow(LessonService::notFound));
    }

    private static void editable(Course course) {
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is locked");
        }
    }

    private Lesson lesson(UUID courseId, UUID lessonId) {
        return lessons.findByIdAndCourseId(lessonId, courseId).orElseThrow(LessonService::notFound);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /** Checks the file itself: an MP4 has "ftyp" at byte 4. */
    private static void requireMp4(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            byte[] head = in.readNBytes(12);
            if (head.length < 12
                    || !Arrays.equals(head, 4, 8, "ftyp".getBytes(StandardCharsets.US_ASCII), 0, 4)) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Kept only to show the owner; never used as a path. */
    private static String displayName(String name) {
        String clean = name.replaceAll("[\\p{Cntrl}/\\\\]", "").strip();
        return clean.length() > 255 ? clean.substring(0, 255) : clean;
    }
}
