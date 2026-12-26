package ir.msi.marketplace.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.marketplace.application.CatalogService;
import ir.msi.marketplace.application.CollaboratorService;
import ir.msi.marketplace.application.CollaboratorService.Credit;
import ir.msi.marketplace.application.CollaboratorService.Input;
import ir.msi.marketplace.application.CollaboratorService.Invitation;
import ir.msi.marketplace.application.CollaboratorService.Overview;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Signed in, except the public list of names beside a published course. */
@RestController
class CollaboratorController {

    record Found(String username, String displayName, String stageName) {
    }

    record Replace(List<Input> collaborators) {
    }

    record Answer(boolean accept) {
    }

    private final CollaboratorService collaborators;
    private final CatalogService catalog;

    CollaboratorController(CollaboratorService collaborators, CatalogService catalog) {
        this.collaborators = collaborators;
        this.catalog = catalog;
    }

    @GetMapping("/api/collaborators/search")
    List<Found> search(@AuthenticationPrincipal AccountPrincipal me, @RequestParam String q) {
        return collaborators.find(me.accountId(), q).stream()
                .map(p -> new Found(p.getUsername(), p.getDisplayName(), p.getStageName())).toList();
    }

    @GetMapping("/api/courses/{id}/collaborators")
    Overview overview(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return collaborators.overview(me.accountId(), id);
    }

    @PutMapping("/api/courses/{id}/collaborators")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void replace(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @RequestBody Replace body) {
        collaborators.replace(me.accountId(), id, body.collaborators() == null ? List.of() : body.collaborators());
    }

    @GetMapping("/api/collaborations")
    List<Invitation> invitations(@AuthenticationPrincipal AccountPrincipal me) {
        return collaborators.invitations(me.accountId());
    }

    @PutMapping("/api/collaborations/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void answer(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId, @RequestBody Answer body) {
        collaborators.answer(me.accountId(), courseId, body.accept());
    }

    @DeleteMapping("/api/collaborations/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        collaborators.answer(me.accountId(), courseId, false);
    }

    /** Public: who else is named on a course that is on the shelf. */
    @GetMapping("/api/catalog/{id}/collaborators")
    List<Credit> credits(@PathVariable UUID id) {
        catalog.course(id);
        return collaborators.credits(id);
    }
}
