package ir.msi.identity.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.identity.application.UserAdministrationService.UserRow;
import ir.msi.identity.domain.StaffRole;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
class UserAdministrationController {

    private final UserAdministrationService users;

    UserAdministrationController(UserAdministrationService users) {
        this.users = users;
    }

    @GetMapping
    List<UserRow> list() {
        return users.list();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        StaffRole role = me.getAuthorities().stream()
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
        users.softDelete(me.accountId(), role, id);
    }
}
