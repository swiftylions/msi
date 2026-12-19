package ir.msi.identity.web;

import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.domain.Username;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ProfileController {

    record SaveProfileRequest(@NotBlank String username, @NotBlank @Size(max = 60) String displayName,
            @Size(max = 60) String stageName, @NotNull @Size(max = 500) String bio) {
    }

    /** Also the public view: it must never carry the phone number or account id. */
    record ProfileView(String username, String displayName, String stageName, String bio) {

        static ProfileView of(UserProfile p) {
            return new ProfileView(p.getUsername(), p.getDisplayName(), p.getStageName(), p.getBio());
        }
    }

    private final ProfileService profiles;

    ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/profile")
    ProfileView own(Authentication authentication) {
        return profiles.ownProfile(authentication.getName())
                .map(ProfileView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/api/profile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@Valid @RequestBody SaveProfileRequest body, Authentication authentication) {
        String username = Username.normalize(body.username())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid username"));
        String stageName = body.stageName() == null ? "" : body.stageName().strip();
        switch (profiles.save(authentication.getName(), username, body.displayName().strip(), stageName,
                body.bio().strip())) {
            case SAVED -> {
            }
            case USERNAME_TAKEN -> throw new ResponseStatusException(HttpStatus.CONFLICT);
            case USERNAME_LOCKED -> throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    @GetMapping("/api/profiles/{username}")
    ProfileView publicProfile(@PathVariable String username) {
        return Username.normalize(username)
                .flatMap(profiles::byUsername)
                .map(ProfileView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
