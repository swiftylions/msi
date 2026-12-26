package ir.msi.identity.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.domain.StaffRole;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.identity.application.UserAdministrationService.UserRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
class UserAdministrationController {

    record Reason(@NotBlank @Size(max = 1000) String reason) {
    }

    record RoleChange(StaffRole role) {
    }

    private final UserAdministrationService users;

    UserAdministrationController(UserAdministrationService users) {
        this.users = users;
    }

    @GetMapping
    List<UserRow> list() {
        return users.list();
    }

    @PostMapping("/{id}/suspend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void suspend(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Reason body) {
        users.suspend(me.accountId(), siteOwner(me), id, body.reason().strip());
    }

    @PostMapping("/{id}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reactivate(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        users.reactivate(me.accountId(), siteOwner(me), id);
    }

    /** Body {"role": "ADMIN"|"SUPPORT"|"ACCOUNTANT"|null}. SecurityConfig lets only the owner reach it. */
    @PutMapping("/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void role(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @RequestBody RoleChange body) {
        users.changeRole(me.accountId(), id, body.role());
    }

    /** SecurityConfig lets only ADMIN and OWNER this far. */
    private static boolean siteOwner(AccountPrincipal me) {
        return me.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
    }
}
