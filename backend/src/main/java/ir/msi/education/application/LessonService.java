package ir.msi.education.application;

import ir.msi.education.domain.Chapter;
import ir.msi.education.domain.Course;
import ir.msi.education.domain.Lesson;
import ir.msi.education.domain.PersianText;
import ir.msi.education.infrastructure.ChapterRepository;
import ir.msi.education.infrastructure.CourseRepository;
import ir.msi.education.infrastructure.LessonRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LessonService {

    static final int MAX_LESSONS = 300;
    static final int MAX_CHAPTERS = 100;

    public record LessonInfo(UUID id, String title, String videoName, Long videoBytes, Integer durationSeconds,
            boolean preview) {
    }

    public record ChapterInfo(UUID id, String title, List<LessonInfo> lessons) {
    }

    public record ChapterOrder(UUID id, List<UUID> lessonIds) {
    }

    private final CourseRepository courses;
    private final ChapterRepository chapters;
    private final LessonRepository lessons;
    private final FileStorage storage;
    private final VideoFiles videos;
    private final TransactionTemplate transaction;
    private final long maxVideoBytes;

    LessonService(CourseRepository courses, ChapterRepository chapters, LessonRepository lessons,
            FileStorage storage, VideoFiles videos, TransactionTemplate transaction,
            @Value("${msi.storage.max-video-size}") DataSize maxVideoSize) {
        this.courses = courses;
        this.chapters = chapters;
        this.lessons = lessons;
        this.storage = storage;
        this.videos = videos;
        this.transaction = transaction;
        this.maxVideoBytes = maxVideoSize.toBytes();
    }

    /** The course's chapters in order, each with its lessons in order. */
    public List<ChapterInfo> outline(UUID courseId) {
        Map<UUID, List<LessonInfo>> byChapter = lessons.findByCourseIdOrderByPosition(courseId).stream()
                .collect(Collectors.groupingBy(Lesson::getChapterId, Collectors.mapping(
                        l -> new LessonInfo(l.getId(), l.getTitle(), l.getVideoName(), l.getVideoBytes(),
                                l.getDurationSeconds(), l.isPreview()),
                        Collectors.toList())));
        return chapters.findByCourseIdOrderByPosition(courseId).stream()
                .map(c -> new ChapterInfo(c.getId(), c.getTitle(), byChapter.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    public UUID addChapter(Editor editor, UUID courseId, String title) {
        return transaction.execute(status -> {
            changeable(editor, courseId);
            return newChapter(courseId, clean(title)).getId();
        });
    }

    public void renameChapter(Editor editor, UUID courseId, UUID chapterId, String title) {
        transaction.executeWithoutResult(status -> {
            changeable(editor, courseId);
            chapter(courseId, chapterId).rename(clean(title));
        });
    }

    /** Only an empty chapter, so no video is lost by accident. */
    public void removeChapter(Editor editor, UUID courseId, UUID chapterId) {
        transaction.executeWithoutResult(status -> {
            changeable(editor, courseId);
            Chapter chapter = chapter(courseId, chapterId);
            if (lessons.findByCourseIdOrderByPosition(courseId).stream()
                    .anyMatch(l -> l.getChapterId().equals(chapterId))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "chapter has lessons");
            }
            chapters.delete(chapter);
        });
    }

    /** @param chapterId null for the last chapter, which is created if the course has none */
    public UUID add(Editor editor, UUID courseId, UUID chapterId, String title) {
        return transaction.execute(status -> {
            changeable(editor, courseId);
            List<Lesson> existing = lessons.findByCourseIdOrderByPosition(courseId);
            if (existing.size() >= MAX_LESSONS) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "too many lessons");
            }
            Chapter chapter = chapterId != null ? chapter(courseId, chapterId)
                    : chapters.findByCourseIdOrderByPosition(courseId).stream()
                            .reduce((first, second) -> second)
                            .orElseGet(() -> newChapter(courseId, "فصل ۱"));
            int position = existing.isEmpty() ? 1 : existing.getLast().getPosition() + 1;
            return lessons.save(new Lesson(courseId, chapter.getId(), clean(title), position)).getId();
        });
    }

    /** @param preview null to leave it as it is */
    public void update(Editor editor, UUID courseId, UUID lessonId, String title, Boolean preview) {
        transaction.executeWithoutResult(status -> {
            changeable(editor, courseId);
            Lesson lesson = lesson(courseId, lessonId);
            lesson.rename(clean(title));
            if (preview != null) {
                lesson.markPreview(preview);
            }
        });
    }

    /** @param order every chapter and every lesson of the course, once each, as they should now be */
    public void arrange(Editor editor, UUID courseId, List<ChapterOrder> order) {
        transaction.executeWithoutResult(status -> {
            changeable(editor, courseId);
            Map<UUID, Chapter> chapterById = chapters.findByCourseIdOrderByPosition(courseId).stream()
                    .collect(Collectors.toMap(Chapter::getId, Function.identity()));
            Map<UUID, Lesson> lessonById = lessons.findByCourseIdOrderByPosition(courseId).stream()
                    .collect(Collectors.toMap(Lesson::getId, Function.identity()));
            List<UUID> chapterIds = order.stream().map(ChapterOrder::id).toList();
            List<UUID> lessonIds = order.stream().flatMap(c -> c.lessonIds().stream()).toList();
            if (!sameOnce(chapterIds, chapterById.keySet()) || !sameOnce(lessonIds, lessonById.keySet())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "order must list everything once");
            }
            int position = 1;
            for (int i = 0; i < order.size(); i++) {
                chapterById.get(order.get(i).id()).moveTo(i + 1);
                for (UUID lessonId : order.get(i).lessonIds()) {
                    lessonById.get(lessonId).moveTo(order.get(i).id(), position++);
                }
            }
        });
    }

    private static boolean sameOnce(List<UUID> given, Set<UUID> existing) {
        return given.size() == existing.size() && existing.equals(new HashSet<>(given));
    }

    private Chapter newChapter(UUID courseId, String title) {
        List<Chapter> existing = chapters.findByCourseIdOrderByPosition(courseId);
        if (existing.size() >= MAX_CHAPTERS) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "too many chapters");
        }
        int position = existing.isEmpty() ? 1 : existing.getLast().getPosition() + 1;
        return chapters.save(new Chapter(courseId, title, position));
    }

    private Chapter chapter(UUID courseId, UUID chapterId) {
        return chapters.findByIdAndCourseId(chapterId, courseId).orElseThrow(LessonService::notFound);
    }

    private static String clean(String title) {
        return PersianText.normalize(title.strip());
    }

    public void remove(Editor editor, UUID courseId, UUID lessonId) {
        String oldKey = transaction.execute(status -> {
            changeable(editor, courseId);
            Lesson lesson = lesson(courseId, lessonId);
            lessons.delete(lesson);
            return lesson.getVideoKey();
        });
        if (oldKey != null) {
            videos.delete(oldKey);
        }
    }

    /** The upload is received outside any transaction; it can take minutes. */
    public void upload(Editor editor, UUID courseId, UUID lessonId, String fileName, InputStream body)
            throws IOException {
        // Refuse before accepting the bytes.
        String[] lessonTitle = new String[1];
        UUID ownerId = transaction.execute(status -> {
            Course course = (editor.staff() ? courses.findByIdAndDeletedAtIsNull(courseId)
                    : courses.findByIdAndOwnerAccountIdAndDeletedAtIsNull(courseId, editor.accountId()))
                    .orElseThrow(LessonService::notFound);
            if (!editor.staff()) {
                editable(course);
            }
            lessonTitle[0] = lesson(courseId, lessonId).getTitle();
            return course.getOwnerAccountId();
        });
        Path received = storage.receive(body, maxVideoBytes);
        String key = null;
        try {
            requireMp4(received);
            long size = Files.size(received);
            Integer seconds = Mp4.durationSeconds(received);
            key = videos.store(ownerId, courseId, received, size, hostTitle(lessonTitle[0], fileName));
            String saved = key;
            String oldKey = transaction.execute(status -> {
                changeable(editor, courseId);
                Lesson lesson = lesson(courseId, lessonId);
                String previous = lesson.getVideoKey();
                lesson.attachVideo(saved, displayName(fileName), size, seconds);
                return previous;
            });
            if (oldKey != null) {
                videos.delete(oldKey);
            }
        } catch (IOException | RuntimeException e) {
            if (key != null) {
                videos.delete(key);
            }
            throw e;
        } finally {
            storage.discard(received);
        }
    }

    /** The owner may always watch; a reviewer only what has been submitted. */
    public Playback video(UUID accountId, boolean reviewer, UUID lessonId) {
        Lesson lesson = lessons.findById(lessonId).orElseThrow(LessonService::notFound);
        Course course = courses.findByIdAndDeletedAtIsNull(lesson.getCourseId()).orElseThrow(LessonService::notFound);
        boolean allowed = course.getOwnerAccountId().equals(accountId) || (reviewer && !course.isEditable());
        if (!allowed || lesson.getVideoKey() == null) {
            throw notFound();
        }
        return videos.open(lesson.getVideoKey());
    }

    /** A preview lesson's video. The course must still exist and the caller checks publication. */
    public Playback preview(UUID courseId, UUID lessonId) {
        courses.findByIdAndDeletedAtIsNull(courseId).orElseThrow(LessonService::notFound);
        Lesson lesson = lesson(courseId, lessonId);
        if (!lesson.isPreview() || lesson.getVideoKey() == null) {
            throw notFound();
        }
        return videos.open(lesson.getVideoKey());
    }

    /** Any lesson's video. The caller has checked that the viewer is entitled to the course. */
    public Playback content(UUID courseId, UUID lessonId) {
        Lesson lesson = lesson(courseId, lessonId);
        if (lesson.getVideoKey() == null) {
            throw notFound();
        }
        return videos.open(lesson.getVideoKey());
    }

    /** The owner while the course can be changed; staff always. */
    private void changeable(Editor editor, UUID courseId) {
        if (editor.staff()) {
            courses.findForChangeByIdAndDeletedAtIsNull(courseId).orElseThrow(LessonService::notFound);
            return;
        }
        editable(courses.findForChangeByIdAndOwnerAccountIdAndDeletedAtIsNull(courseId, editor.accountId())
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
    /** Not a video, or not a plain MP4/MOV: refused, and the caller's finally block deletes the received file. */
    private static void requireMp4(Path file) {
        if (!Mp4.isPlainVideoContainer(file)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
    }

    /** What the host shows for the video: the lesson's title, which is readable; the uploaded name is a fallback. */
    private static String hostTitle(String lessonTitle, String fileName) {
        String title = displayName(lessonTitle == null ? "" : lessonTitle);
        return title.isBlank() ? displayName(fileName) : title;
    }

    /** Kept only to show the owner; never used as a path. */
    private static String displayName(String name) {
        String clean = name.replaceAll("[\\p{Cntrl}/\\\\]", "").strip();
        return clean.length() > 255 ? clean.substring(0, 255) : clean;
    }
}
