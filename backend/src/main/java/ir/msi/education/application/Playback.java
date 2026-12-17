package ir.msi.education.application;

import java.net.URI;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** How a video reaches the viewer: streamed from our own disk, or by a short-lived link at the video host. */
public record Playback(Resource file, URI link, URI hls) {

    public static Playback of(Resource file) {
        return new Playback(file, null, null);
    }

    /** @param link a single MP4 file; @param hls the adaptive playlist with every quality, or null */
    public static Playback redirect(URI link, URI hls) {
        return new Playback(null, link, hls);
    }

    /**
     * @param as "json": say which links exist instead of redirecting, so the player can choose adaptive quality
     */
    public ResponseEntity<?> respond(String as) {
        if (!"json".equals(as)) {
            return response();
        }
        var body = new java.util.LinkedHashMap<String, String>();
        body.put("mp4", link == null ? null : link.toString());
        body.put("hls", hls == null ? null : hls.toString());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /** The link is private to this viewer and expires, so it must never be cached or shared. */
    public ResponseEntity<Resource> response() {
        if (link != null) {
            return ResponseEntity.status(HttpStatus.FOUND).location(link).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("video/mp4")).body(file);
    }
}
