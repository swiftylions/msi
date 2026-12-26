package ir.msi.education.web;

import ir.msi.education.application.ProfileImages;
import ir.msi.education.application.ProfileImages.Kind;
import ir.msi.identity.domain.Username;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Duration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Profile pictures: the request body is the image itself. */
@RestController
class ProfileImageController {

    private final ProfileImages images;

    ProfileImageController(ProfileImages images) {
        this.images = images;
    }

    @PutMapping(path = "/api/profile/avatar", consumes = {"image/jpeg", "image/png"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void avatar(Authentication me, HttpServletRequest request) throws IOException {
        images.upload(me.getName(), Kind.AVATAR, request.getInputStream());
    }

    @PutMapping(path = "/api/profile/header", consumes = {"image/jpeg", "image/png"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void header(Authentication me, HttpServletRequest request) throws IOException {
        images.upload(me.getName(), Kind.HEADER, request.getInputStream());
    }

    @DeleteMapping("/api/profile/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeAvatar(Authentication me) {
        images.remove(me.getName(), Kind.AVATAR);
    }

    @DeleteMapping("/api/profile/header")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeHeader(Authentication me) {
        images.remove(me.getName(), Kind.HEADER);
    }

    @GetMapping("/api/profiles/{username}/avatar")
    ResponseEntity<Resource> showAvatar(@PathVariable String username) {
        return show(username, Kind.AVATAR);
    }

    @GetMapping("/api/profiles/{username}/header")
    ResponseEntity<Resource> showHeader(@PathVariable String username) {
        return show(username, Kind.HEADER);
    }

    /** Staff: removes the pictures, text and links of a profile that breaks the rules. */
    @PostMapping("/api/admin/profiles/{username}/clear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clear(@PathVariable String username) {
        images.clear(Username.normalize(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    private ResponseEntity<Resource> show(String username, Kind kind) {
        String name = Username.normalize(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(images.load(name, kind));
    }
}
