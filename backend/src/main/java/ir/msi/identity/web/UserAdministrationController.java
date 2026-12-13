package ir.msi.identity.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.identity.application.UserAdministrationService.UserRow;
import ir.msi.identity.domain.StaffRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
class UserAdministrationController {

    record Reason(@NotBlank @Size(max = 1000) String reason) {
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
        users.suspend(me.accountId(), role(me), id, body.reason().strip());
    }

    @PostMapping("/{id}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reactivate(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        users.reactivate(me.accountId(), role(me), id);
    }

    private static StaffRole role(AccountPrincipal me) {
        return me.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(name -> name.substring(5))
                .map(name -> {
                    try {
                        return StaffRole.valueOf(name);
                    } catch (IllegalArgumentException ignored) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }
}
