package ir.msi.education.web;

import ir.msi.education.application.CourseLifecycleService;
import ir.msi.education.application.CourseLifecycleService.Suspension;
import ir.msi.education.application.CourseService;
import ir.msi.education.domain.CourseDetails;
import ir.msi.identity.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin routes are restricted to ADMIN and OWNER in SecurityConfig. */
@RestController
class AdminCourseController {

    record CourseRow(UUID id, UUID ownerAccountId, CourseDetails details, Instant createdAt, boolean archived,
            boolean ownedByCurrentAccount) {
    }

    record SuspendRequest(@NotBlank @Size(max = 2000) String internalReport,
            @NotBlank @Size(max = 1000) String ownerMessage) {
    }

    record Note(@NotBlank @Size(max = 1000) String note) {
    }

    private final CourseService courses;
    private final CourseLifecycleService lifecycle;

    AdminCourseController(CourseService courses, CourseLifecycleService lifecycle) {
        this.courses = courses;
        this.lifecycle = lifecycle;
    }

    @GetMapping("/api/admin/courses")
    List<CourseRow> list(@AuthenticationPrincipal AccountPrincipal me) {
        return courses.manageable().stream()
                .map(c -> new CourseRow(c.getId(), c.getOwnerAccountId(), c.details(), c.getCreatedAt(),
                        c.isArchived(), me.accountId().equals(c.getOwnerAccountId())))
                .toList();
    }

    @PostMapping("/api/admin/courses/{id}/suspend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void suspend(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody SuspendRequest body) {
        lifecycle.suspend(me.accountId(), id, body.internalReport(), body.ownerMessage());
    }

    @GetMapping("/api/admin/suspensions")
    List<Suspension> suspensions() {
        return lifecycle.suspensions();
    }

    @PostMapping("/api/admin/suspensions/{id}/lift")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void lift(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.liftSuspension(me.accountId(), siteOwner(me), id);
    }

    @PostMapping("/api/admin/suspensions/{id}/request-changes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sendBack(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Note body) {
        lifecycle.sendBack(me.accountId(), siteOwner(me), id, body.note());
    }

    /** Deliberately reserved for OWNER in SecurityConfig: physically removes course content and media. */
    @DeleteMapping("/api/admin/suspensions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.deleteSuspended(me.accountId(), id);
    }

    /** Reserved for OWNER in SecurityConfig: removes any course, even a sold one, with its media. */
    @DeleteMapping("/api/admin/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteForGood(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.deleteForGood(me.accountId(), id);
    }

    private static boolean siteOwner(AccountPrincipal me) {
        return me.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
    }
}
