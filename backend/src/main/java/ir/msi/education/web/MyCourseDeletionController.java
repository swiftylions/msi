package ir.msi.education.web;

import ir.msi.education.application.CourseTrashService;
import ir.msi.education.application.CourseTrashService.OwnerDeletionNotice;
import ir.msi.identity.AccountPrincipal;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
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
}
