package ir.msi.education.web;

import ir.msi.education.application.CourseService;
import ir.msi.education.application.CourseTrashService;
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

    record CourseRow(UUID id, UUID ownerAccountId, CourseDetails details, Instant createdAt,
            boolean ownedByCurrentAccount) {
    }

    record DeleteRequest(@NotBlank @Size(max = 2000) String internalReport,
            @NotBlank @Size(max = 1000) String ownerMessage, boolean allowOwnerEditAfterRestore) {
    }

    private final CourseService courses;
    private final CourseTrashService trash;

    AdminCourseController(CourseService courses, CourseTrashService trash) {
        this.courses = courses;
        this.trash = trash;
    }

    @GetMapping("/api/admin/courses")
    List<CourseRow> list(@AuthenticationPrincipal AccountPrincipal me) {
        return courses.allActive().stream()
                .map(c -> new CourseRow(c.getId(), c.getOwnerAccountId(), c.details(), c.getCreatedAt(),
                        me.accountId().equals(c.getOwnerAccountId())))
                .toList();
    }

    @DeleteMapping("/api/admin/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody DeleteRequest body) {
        trash.softDeleteByStaff(me.accountId(), id, body.internalReport(), body.ownerMessage(),
                body.allowOwnerEditAfterRestore());
    }

    @GetMapping("/api/admin/trash/courses")
    List<CourseTrashService.TrashItem> trash() {
        return trash.trash();
    }

    @PostMapping("/api/admin/trash/courses/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        trash.restore(me.accountId(), id);
    }

    /** Deliberately reserved for OWNER; this physically removes course content and media. */
    @DeleteMapping("/api/admin/trash/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void permanentlyDelete(@PathVariable UUID id) {
        trash.permanentlyDelete(id);
    }
}
