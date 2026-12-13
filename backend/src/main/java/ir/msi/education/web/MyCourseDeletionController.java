package ir.msi.education.web;

import ir.msi.education.application.CourseTrashService;
import ir.msi.education.application.CourseTrashService.OwnerDeletionNotice;
import ir.msi.identity.AccountPrincipal;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Owner-facing, private deletion notices; internal moderation reports are never returned here. */
@RestController
class MyCourseDeletionController {

    private final CourseTrashService trash;

    MyCourseDeletionController(CourseTrashService trash) {
        this.trash = trash;
    }

    @GetMapping("/api/my-courses/deletion-notices")
    List<OwnerDeletionNotice> notices(@AuthenticationPrincipal AccountPrincipal me) {
        return trash.noticesForOwner(me.accountId());
    }

    @GetMapping("/api/my-courses/trash")
    List<OwnerDeletionNotice> personalTrash(@AuthenticationPrincipal AccountPrincipal me) {
        return trash.personalTrash(me.accountId());
    }

    @PostMapping("/api/my-courses/trash/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        trash.restoreOwned(me.accountId(), id);
    }

    @DeleteMapping("/api/my-courses/trash/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void permanentlyDelete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        trash.permanentlyDeleteOwned(me.accountId(), id);
    }
}
