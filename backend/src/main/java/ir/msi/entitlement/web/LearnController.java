package ir.msi.entitlement.web;

import ir.msi.entitlement.application.LearningService;
import ir.msi.entitlement.application.LearningService.LearnCourse;
import ir.msi.entitlement.application.LearningService.Owned;
import ir.msi.entitlement.application.LearningService.Viewer;
import ir.msi.identity.AccountPrincipal;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/learn")
class LearnController {

    record Position(int positionSeconds, boolean ended) {
    }

    private final LearningService learning;

    LearnController(LearningService learning) {
        this.learning = learning;
    }

    @GetMapping
    List<Owned> owned(@AuthenticationPrincipal AccountPrincipal me) {
        return learning.owned(me.accountId());
    }

    @GetMapping("/{courseId}")
    LearnCourse course(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        return learning.course(viewer(me), courseId);
    }

    @GetMapping("/{courseId}/cover")
    ResponseEntity<Resource> cover(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(learning.cover(viewer(me), courseId));
    }

    @GetMapping("/{courseId}/lessons/{lessonId}/video")
    ResponseEntity<Resource> video(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID lessonId) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("video/mp4"))
                .body(learning.video(viewer(me), courseId, lessonId));
    }

    @PutMapping("/{courseId}/lessons/{lessonId}/progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void progress(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @PathVariable UUID lessonId, @RequestBody Position body) {
        learning.record(viewer(me), courseId, lessonId, body.positionSeconds(), body.ended());
    }

    private static Viewer viewer(AccountPrincipal me) {
        return new Viewer(me.accountId(), me.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_OWNER")));
    }
}
