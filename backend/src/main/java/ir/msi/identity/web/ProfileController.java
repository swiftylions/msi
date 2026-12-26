package ir.msi.identity.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.application.FollowService;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.application.ProfileService.Details;
import ir.msi.identity.domain.LinkKind;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.domain.Username;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ProfileController {

    /**
     * The optional fields may be left out (null) to keep what is saved; {@code links} replaces all links, and a blank
     * address removes one. {@code birthYear} is a Persian year.
     */
    record SaveProfileRequest(@NotBlank String username, @NotBlank @Size(max = 60) String displayName,
            @Size(max = 60) String stageName, @NotNull @Size(max = 500) String bio, @Size(max = 60) String activity,
            @Min(1300) @Max(1500) Short birthYear, Boolean showAge, Map<LinkKind, @Size(max = 200) String> links) {
    }

    /**
     * Also the public view: it must never carry the phone number or account id. The birth year is there for others only
     * when its owner chose to show it.
     *
     * @param version changes with every edit; put it in picture addresses so a new picture shows at once
     */
    record ProfileView(String username, String displayName, String stageName, String bio, String activity,
            Short birthYear, boolean showAge, Map<LinkKind, String> links, boolean hasAvatar, boolean hasHeader,
            long version, long followers) {

        static ProfileView of(UserProfile p, long followers, boolean own) {
            boolean shown = own || p.isShowAge();
            return new ProfileView(p.getUsername(), p.getDisplayName(), p.getStageName(), p.getBio(), p.getActivity(),
                    shown ? p.getBirthYear() : null, p.isShowAge(), p.getLinks(), p.getAvatarKey() != null,
                    p.getHeaderKey() != null, p.getVersion(), followers);
        }
    }

    record Following(boolean following) {
    }

    private final ProfileService profiles;
    private final FollowService follows;

    ProfileController(ProfileService profiles, FollowService follows) {
        this.profiles = profiles;
        this.follows = follows;
    }

    @GetMapping("/api/profile")
    ProfileView own(Authentication authentication) {
        return profiles.ownProfile(authentication.getName())
                .map(p -> ProfileView.of(p, follows.followers(p.getAccountId()), true))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/api/profile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@Valid @RequestBody SaveProfileRequest body, Authentication authentication) {
        String username = Username.normalize(body.username())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid username"));
        String stageName = body.stageName() == null ? "" : body.stageName().strip();
        Details details = new Details(body.activity() == null ? null : body.activity().strip(), body.birthYear(),
                body.showAge(), body.links() == null ? null : links(body.links()));
        switch (profiles.save(authentication.getName(), username, body.displayName().strip(), stageName,
                body.bio().strip(), details)) {
            case SAVED -> {
            }
            case USERNAME_TAKEN -> throw new ResponseStatusException(HttpStatus.CONFLICT);
            case USERNAME_LOCKED -> throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    private static Map<LinkKind, String> links(Map<LinkKind, String> raw) {
        try {
            return ProfileService.cleanLinks(new EnumMap<>(raw));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid link", e);
        }
    }

    @GetMapping("/api/profiles/{username}")
    ProfileView publicProfile(@PathVariable String username) {
        return Username.normalize(username)
                .flatMap(profiles::byUsername)
                .map(p -> ProfileView.of(p, follows.followers(p.getAccountId()), false))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/api/profiles/{username}/follow")
    Following following(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String username) {
        UUID target = Username.normalize(username).flatMap(profiles::byUsername).map(UserProfile::getAccountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new Following(follows.isFollowing(me.accountId(), target));
    }

    @PutMapping("/api/profiles/{username}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void follow(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String username) {
        follows.follow(me.accountId(), Username.normalize(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    @DeleteMapping("/api/profiles/{username}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String username) {
        follows.unfollow(me.accountId(), Username.normalize(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }
}
