package ir.msi.education.web;

import ir.msi.education.application.CourseLifecycleService;
import ir.msi.education.application.CourseLifecycleService.TrashItem;
import ir.msi.identity.AccountPrincipal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MyTrashController {

    private final CourseLifecycleService lifecycle;

    MyTrashController(CourseLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @GetMapping("/api/my-courses/trash")
    List<TrashItem> list(@AuthenticationPrincipal AccountPrincipal me) {
        return lifecycle.trashOf(me.accountId());
    }

    @PostMapping("/api/my-courses/trash/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.restore(me.accountId(), id);
    }

    @DeleteMapping("/api/my-courses/trash/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteForever(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.deleteForever(me.accountId(), id);
    }
}
