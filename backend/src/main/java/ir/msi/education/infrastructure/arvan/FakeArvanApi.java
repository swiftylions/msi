package ir.msi.education.infrastructure.arvan;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * A pretend ArvanCloud for tests and for trying the flow without a key (MSI_VIDEO_STORAGE=arvan-mock).
 * Its links point nowhere, so a browser cannot play them.
 */
@Component
@ConditionalOnProperty(name = "msi.video.storage", havingValue = "arvan-mock")
public class FakeArvanApi implements ArvanApi {

    /** channel id to its IP lock */
    public final Map<String, Boolean> channels = new ConcurrentHashMap<>();
    /** channel id to its title, as last set */
    public final Map<String, String> titles = new ConcurrentHashMap<>();
    /** video id to the channel that holds it */
    public final Map<String, String> videos = new ConcurrentHashMap<>();
    /** The viewer IP of each links() call, in order; null when the link was not bound. */
    public final List<String> linkIps = new CopyOnWriteArrayList<>();
    public volatile Instant lastExpiry;

    @Override
    public String createChannel(String title, boolean ipLock) {
        String id = UUID.randomUUID().toString();
        channels.put(id, ipLock);
        titles.put(id, title);
        return id;
    }

    @Override
    public void setIpLock(String channelId, boolean on) {
        channels.put(channelId, on);
    }

    @Override
    public void renameChannel(String channelId, String title) {
        if (!channels.containsKey(channelId)) {
            throw new ArvanException("no such channel");
        }
        titles.put(channelId, title);
    }

    @Override
    public String upload(String channelId, Path file, String fileName, String title) {
        if (!channels.containsKey(channelId)) {
            throw new ArvanException("no such channel");
        }
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        videos.put(id, channelId);
        return id;
    }

    @Override
    public Links links(String videoId, Instant expires, String viewerIp) {
        if (!videos.containsKey(videoId)) {
            throw new ArvanException("no such video");
        }
        linkIps.add(viewerIp);
        lastExpiry = expires;
        String base = "https://fake.arvanvod.invalid/" + videoId + "/token/" + expires.getEpochSecond() + "/x/";
        return new Links(List.of(base + "h_240_50k.mp4?secure=true", base + "h_720_50k.mp4?secure=true",
                base + "h_360_50k.mp4?secure=true"), base + "master.m3u8?secure=true");
    }

    @Override
    public void deleteVideo(String videoId) {
        videos.remove(videoId);
    }
}
