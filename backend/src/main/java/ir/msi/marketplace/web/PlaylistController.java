package ir.msi.marketplace.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.domain.Username;
import ir.msi.marketplace.application.PlaylistService;
import ir.msi.marketplace.application.PlaylistService.Containing;
import ir.msi.marketplace.application.PlaylistService.Detail;
import ir.msi.marketplace.application.PlaylistService.Mine;
import ir.msi.marketplace.application.PlaylistService.Shared;
import ir.msi.marketplace.domain.Playlist.Kind;
import ir.msi.marketplace.domain.Playlist.Visibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class PlaylistController {

    record Edit(@NotBlank @Size(max = 100) String title, @NotNull Visibility visibility) {
    }

    record Show(@NotNull Visibility visibility) {
    }

    record Order(@NotNull @Size(max = 500) List<@NotNull UUID> courseIds) {
    }

    private final PlaylistService playlists;

    PlaylistController(PlaylistService playlists) {
        this.playlists = playlists;
    }

    @GetMapping("/api/my-playlists")
    Mine mine(@AuthenticationPrincipal AccountPrincipal me) {
        return playlists.mine(me.accountId());
    }

    @PutMapping("/api/my-playlists/visibility/{kind}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void show(@AuthenticationPrincipal AccountPrincipal me, @PathVariable Kind kind, @Valid @RequestBody Show body) {
        playlists.showBuiltIn(me.accountId(), kind, body.visibility());
    }

    @PostMapping("/api/my-playlists")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> create(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody Edit body) {
        return Map.of("id", playlists.create(me.accountId(), body.title().strip(), body.visibility()));
    }

    @GetMapping("/api/my-playlists/containing/{courseId}")
    Containing containing(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        return playlists.containing(me.accountId(), courseId);
    }

    @GetMapping("/api/my-playlists/favorites")
    Detail favorites(@AuthenticationPrincipal AccountPrincipal me) {
        return playlists.favorites(me.accountId());
    }

    @GetMapping("/api/my-playlists/favorites/ids")
    List<UUID> favoriteIds(@AuthenticationPrincipal AccountPrincipal me) {
        return playlists.favoriteIds(me.accountId());
    }

    @PutMapping("/api/my-playlists/favorites/courses/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addFavorite(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        playlists.addFavorite(me.accountId(), courseId);
    }

    @DeleteMapping("/api/my-playlists/favorites/courses/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeFavorite(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        playlists.removeFavorite(me.accountId(), courseId);
    }

    @GetMapping("/api/my-playlists/{id}")
    Detail own(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return playlists.own(me.accountId(), id);
    }

    @PutMapping("/api/my-playlists/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Edit body) {
        playlists.update(me.accountId(), id, body.title().strip(), body.visibility());
    }

    @DeleteMapping("/api/my-playlists/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        playlists.delete(me.accountId(), id);
    }

    @PutMapping("/api/my-playlists/{id}/courses/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void add(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @PathVariable UUID courseId) {
        playlists.add(me.accountId(), id, courseId);
    }

    @DeleteMapping("/api/my-playlists/{id}/courses/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @PathVariable UUID courseId) {
        playlists.remove(me.accountId(), id, courseId);
    }

    @PutMapping("/api/my-playlists/{id}/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reorder(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Order body) {
        playlists.reorder(me.accountId(), id, body.courseIds());
    }

    @GetMapping("/api/playlists/{id}")
    Shared shared(@PathVariable UUID id) {
        return playlists.shared(id);
    }

    @GetMapping("/api/profiles/{username}/playlists")
    List<Detail> onProfile(@PathVariable String username) {
        return playlists.onProfile(Username.normalize(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }
}
