package ir.msi.education.application;

import ir.msi.education.infrastructure.VideoTables;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Site-wide video options the owner can change while the site runs. */
@Service
public class VideoSettings {

    static final String IP_LOCK = "ip_lock";

    public record Current(String storage, boolean ipLock, long linkMinutes) {
    }

    private final VideoTables tables;
    private final VideoHost host;
    private final String storageMode;
    private final Duration linkLifetime;

    VideoSettings(VideoTables tables, VideoHost host, @Value("${msi.video.storage}") String storageMode,
            @Value("${msi.video.link-lifetime}") Duration linkLifetime) {
        this.tables = tables;
        this.host = host;
        this.storageMode = storageMode;
        this.linkLifetime = linkLifetime;
    }

    /** When on, a video link only plays for the IP address that asked for it. Off unless the owner turns it on. */
    public boolean ipLock() {
        return tables.ipLock();
    }

    public Duration linkLifetime() {
        return linkLifetime;
    }

    public Current current() {
        return new Current(storageMode, ipLock(), linkLifetime.toMinutes());
    }

    /** Renames channels whose title no longer matches their owner. Nothing to do on our own disk. */
    public int syncChannelTitles() {
        return host.enabled() ? host.syncChannelTitles() : 0;
    }

    /**
     * Changes the existing channels first and the saved setting last, so a half-done change can simply be repeated.
     * With videos on our own disk there is no host to change.
     */
    public void setIpLock(boolean on) {
        if (host.enabled()) {
            host.applyIpLock(on);
        }
        tables.saveSetting(IP_LOCK, Boolean.toString(on));
    }
}
