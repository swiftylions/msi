package ir.msi.education.infrastructure.arvan;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** The few calls we make to the ArvanCloud video API (see docs/reference/ARVAN_VOD_API_NOTES.md). */
public interface ArvanApi {

    /** Signed MP4 links of a video; empty while Arvan is still converting it. */
    record Links(List<String> mp4) {
    }

    /** A channel with secure links always on; its secret key is made here and never leaves Arvan. Returns its id. */
    String createChannel(String title, boolean ipLock);

    void setIpLock(String channelId, boolean on);

    /** Uploads the file by TUS and starts the conversion. Returns the video id. */
    String upload(String channelId, Path file, String fileName, String title);

    /** @param viewerIp null: the link works from any address */
    Links links(String videoId, Instant expires, String viewerIp);

    void deleteVideo(String videoId);
}
