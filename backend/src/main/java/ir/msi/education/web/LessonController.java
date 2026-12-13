package ir.msi.education.web;

import ir.msi.education.application.LessonService;
import ir.msi.education.application.LessonService.ChapterOrder;
import ir.msi.identity.AccountPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LessonController {

    record Title(@NotBlank @Size(max = 150) String title) {
    }

    record NewLesson(@NotBlank @Size(max = 120) String title, UUID chapterId) {
    }

    record LessonChange(@NotBlank @Size(max = 120) String title, Boolean preview) {
    }

    record ChapterEntry(@NotNull UUID id, @NotNull @Size(max = 300) List<@NotNull UUID> lessonIds) {
    }

    record Outline(@NotNull @Size(max = 100) List<@NotNull @Valid ChapterEntry> chapters) {
    }

    record Created(UUID id) {
    }

    private final LessonService lessons;

    LessonController(LessonService lessons) {
        this.lessons = lessons;
    }

    @PostMapping("/api/courses/{courseId}/chapters")
    @ResponseStatus(HttpStatus.CREATED)
    Created addChapter(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @Valid @RequestBody Title body) {
        return new Created(lessons.addChapter(me.accountId(), courseId, body.title()));
    }

    @PutMapping("/api/courses/{courseId}/chapters/{chapterId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameChapter(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID chapterId, @Valid @RequestBody Title body) {
        lessons.renameChapter(me.accountId(), courseId, chapterId, body.title());
    }

    @DeleteMapping("/api/courses/{courseId}/chapters/{chapterId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeChapter(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID chapterId) {
        lessons.removeChapter(me.accountId(), courseId, chapterId);
    }

    @PostMapping("/api/courses/{courseId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    Created add(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @Valid @RequestBody NewLesson body) {
        return new Created(lessons.add(me.accountId(), courseId, body.chapterId(), body.title()));
    }

    @PutMapping("/api/courses/{courseId}/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID lessonId, @Valid @RequestBody LessonChange body) {
        lessons.update(me.accountId(), courseId, lessonId, body.title(), body.preview());
    }

    /** Chapter order, lesson order, and which chapter each lesson is in. */
    @PutMapping("/api/courses/{courseId}/outline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void arrange(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @Valid @RequestBody Outline body) {
        lessons.arrange(me.accountId(), courseId, body.chapters().stream()
                .map(c -> new ChapterOrder(c.id(), c.lessonIds()))
                .toList());
    }

    @DeleteMapping("/api/courses/{courseId}/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID lessonId) {
        lessons.remove(me.accountId(), courseId, lessonId);
    }

    /** The request body is the file itself, streamed straight to disk. */
    @PutMapping(path = "/api/courses/{courseId}/lessons/{lessonId}/video", consumes = "video/mp4")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void upload(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID lessonId, @RequestParam(defaultValue = "video.mp4") String name,
            HttpServletRequest request) throws IOException {
        lessons.upload(me.accountId(), courseId, lessonId, name, request.getInputStream());
    }

    /** Spring answers Range requests for a Resource, so seeking does not re-download. */
    @GetMapping("/api/lessons/{lessonId}/video")
    ResponseEntity<Resource> video(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID lessonId) {
        boolean reviewer = me.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_OWNER"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("video/mp4"))
                .body(lessons.video(me.accountId(), reviewer, lessonId));
    }
}
