package ir.msi.entitlement.web;

import ir.msi.entitlement.application.GrantService;
import ir.msi.entitlement.application.GrantService.Grant;
import ir.msi.identity.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Under /api/admin, so SecurityConfig restricts it to ADMIN and OWNER. */
@RestController
@RequestMapping("/api/admin/access")
class GrantController {

    record NewGrant(@NotBlank @Size(max = 32) String phone, @NotNull UUID courseId) {
    }

    private final GrantService grants;

    GrantController(GrantService grants) {
        this.grants = grants;
    }

    @GetMapping
    List<Grant> list() {
        return grants.active();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void grant(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody NewGrant body) {
        grants.grant(me.accountId(), body.phone(), body.courseId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        grants.revoke(me.accountId(), id);
    }
}
