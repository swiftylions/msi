package ir.msi.education.application;

import java.net.URI;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** How a video reaches the viewer: streamed from our own disk, or by a short-lived link at the video host. */
public record Playback(Resource file, URI link, java.util.List<Quality> qualities, URI hls) {

    /** One MP4 file of the video at one height (pixels). */
    public record Quality(int height, URI url) {
    }

    public static Playback of(Resource file) {
        return new Playback(file, null, java.util.List.of(), null);
    }

    /** @param link the best MP4 file; @param qualities every MP4 file, so the viewer can pick one */
    public static Playback redirect(URI link, java.util.List<Quality> qualities) {
        return new Playback(null, link, qualities, null);
    }

    /** The same video with the adaptive HLS playlist the player tries first (null: the host has none yet). */
    public Playback withHls(URI playlist) {
        return new Playback(file, link, qualities, playlist);
    }

    /**
     * @param as "json": say how to play instead of redirecting. With an HLS playlist that is the only link given
     *           (no ready-made MP4 file for a download manager to pick up); "mp4": the MP4 files, which the player asks for
     *           only when HLS does not play in this browser
     */
    public ResponseEntity<?> respond(String as) {
        if ("mp4".equals(as) && hls != null) {
            return ResponseEntity.notFound().build(); // the player never needs the MP4 files when HLS exists
        }
        if (!"json".equals(as) && !"mp4".equals(as)) {
            return response();
        }
        var body = new java.util.LinkedHashMap<String, Object>();
        if ("json".equals(as) && hls != null) {
            body.put("hls", hls.toString());
            body.put("mp4", null);
            body.put("qualities", java.util.List.of());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
        }
        body.put("mp4", link == null ? null : link.toString());
        body.put("qualities", qualities.stream().map(q -> java.util.Map.of("height", q.height(), "url", q.url().toString())).toList());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /** The link is private to this viewer and expires, so it must never be cached or shared. */
    public ResponseEntity<Resource> response() {
        if (hls != null) {
            return ResponseEntity.notFound().build(); // with HLS the MP4 files are not handed out at all
        }
        if (link != null) {
            return ResponseEntity.status(HttpStatus.FOUND).location(link).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("video/mp4")).body(file);
    }
}
