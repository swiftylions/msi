package ir.msi.education.application;

import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Where a lesson's video lives: our disk for old keys, the video host for keys with its prefix. */
@Component
public class VideoFiles {

    private final FileStorage storage;
    private final VideoHost host;

    VideoFiles(FileStorage storage, VideoHost host) {
        this.storage = storage;
        this.host = host;
    }

    /** Takes over the received file and returns the key to save. */
    String store(UUID ownerId, UUID courseId, Path received, long size, String fileName) throws java.io.IOException {
        if (host.enabled()) {
            return host.put(ownerId, fileName, received, size, fileName);
        }
        String key = "users/%s/courses/%s/videos/%s.mp4".formatted(ownerId, courseId, UUID.randomUUID());
        storage.store(received, key);
        return key;
    }

    public Playback open(String key) {
        return hosted(key) ? host.open(key) : Playback.of(storage.load(key));
    }

    public void delete(String key) {
        if (hosted(key)) {
            host.delete(key);
        } else {
            storage.delete(key);
        }
    }

    public static boolean hosted(String key) {
        return key.startsWith(VideoHost.PREFIX);
    }
}
