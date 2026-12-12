package ir.msi.education.web;

import ir.msi.education.application.LessonService;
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

    record NewLesson(@NotBlank @Size(max = 120) String title) {
    }

    record Order(@NotNull @Size(max = 300) List<@NotNull UUID> lessonIds) {
    }

    record Created(UUID id) {
    }

    private final LessonService lessons;

    LessonController(LessonService lessons) {
        this.lessons = lessons;
    }

    @PostMapping("/api/courses/{courseId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    Created add(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @Valid @RequestBody NewLesson body) {
        return new Created(lessons.add(me.accountId(), courseId, body.title()));
    }

    @PutMapping("/api/courses/{courseId}/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rename(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID lessonId, @Valid @RequestBody NewLesson body) {
        lessons.rename(me.accountId(), courseId, lessonId, body.title());
    }

    @PutMapping("/api/courses/{courseId}/lesson-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reorder(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @Valid @RequestBody Order body) {
        lessons.reorder(me.accountId(), courseId, body.lessonIds());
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
