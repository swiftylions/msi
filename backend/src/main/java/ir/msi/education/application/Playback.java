package ir.msi.education.application;

import java.net.URI;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** How a video reaches the viewer: streamed from our own disk, or by a short-lived link at the video host. */
public record Playback(Resource file, URI link, java.util.List<Quality> qualities) {

    /** One MP4 file of the video at one height (pixels). */
    public record Quality(int height, URI url) {
    }

    public static Playback of(Resource file) {
        return new Playback(file, null, java.util.List.of());
    }

    /** @param link the best MP4 file; @param qualities every MP4 file, so the viewer can pick one */
    public static Playback redirect(URI link, java.util.List<Quality> qualities) {
        return new Playback(null, link, qualities);
    }

    /**
     * @param as "json": say which links exist instead of redirecting, so the player can offer a quality choice
     */
    public ResponseEntity<?> respond(String as) {
        if (!"json".equals(as)) {
            return response();
        }
        var body = new java.util.LinkedHashMap<String, Object>();
        body.put("mp4", link == null ? null : link.toString());
        body.put("qualities", qualities.stream().map(q -> java.util.Map.of("height", q.height(), "url", q.url().toString())).toList());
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
