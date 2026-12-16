package ir.msi.education.application;

import java.net.URI;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** How a video reaches the viewer: streamed from our own disk, or by a short-lived link at the video host. */
public record Playback(Resource file, URI link) {

    public static Playback of(Resource file) {
        return new Playback(file, null);
    }

    public static Playback redirect(URI link) {
        return new Playback(null, link);
    }

    /** The link is private to this viewer and expires, so it must never be cached or shared. */
    public ResponseEntity<Resource> response() {
        if (link != null) {
            return ResponseEntity.status(HttpStatus.FOUND).location(link).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("video/mp4")).body(file);
    }
}
