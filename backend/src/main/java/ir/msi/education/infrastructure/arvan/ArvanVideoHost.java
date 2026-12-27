package ir.msi.education.infrastructure.arvan;

import ir.msi.education.application.Playback;
import ir.msi.education.application.VideoHost;
import ir.msi.education.infrastructure.VideoTables;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

/**
 * Videos on ArvanCloud: one channel per teacher, created on their first upload. Nothing here decides who may watch;
 * the caller has done that. We only ask Arvan for a short-lived link after that check.
 */
@Component
class ArvanVideoHost implements VideoHost {

    private static final Logger log = LoggerFactory.getLogger(ArvanVideoHost.class);
    private static final Pattern HEIGHT = Pattern.compile("/h_(\\d+)_");

    private final ObjectProvider<ArvanApi> api;
    private final VideoTables tables;
    private final ProfileService profiles;
    private final Duration linkLifetime;
    private final String mode;
    private final Object[] locks = new Object[32];

    ArvanVideoHost(ObjectProvider<ArvanApi> api, VideoTables tables, ProfileService profiles,
            @Value("${msi.video.link-lifetime}") Duration linkLifetime, @Value("${msi.video.storage}") String mode) {
        this.mode = mode;
        this.api = api;
        this.tables = tables;
        this.profiles = profiles;
        this.linkLifetime = linkLifetime;
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new Object();
        }
    }

    @Override
    public boolean enabled() {
        return !"local".equals(mode);
    }

    @Override
    public String put(UUID ownerId, String title, Path file, long size, String fileName) {
        ArvanApi arvan = arvan();
        try {
            String channel = channelOf(ownerId, arvan);
            renameIfNeeded(ownerId, channel, arvan);
            return PREFIX + arvan.upload(channel, file, fileName, title);
        } catch (ArvanException e) {
            log.warn("could not store a video on ArvanCloud", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "video host failed");
        }
    }

    @Override
    public Playback open(String key) {
        ArvanApi arvan = arvan();
        String ip = null;
        if (tables.ipLock()) {
            ip = viewerIp();
            if (ip == null) {
                // Fail closed: a link bound to an unknown address would be bound to nobody.
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "viewer address unknown");
            }
        }
        ArvanApi.Links found;
        try {
            found = arvan.links(videoId(key), Instant.now().plus(linkLifetime), ip);
        } catch (ArvanException e) {
            log.warn("could not get a video link from ArvanCloud", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "video host failed");
        }
        List<String> links = found.mp4();
        if (links.isEmpty()) {
            // Arvan is still converting the upload.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "video is still being prepared");
        }
        Playback playback = Playback.redirect(URI.create(best(links)), links.stream()
                .map(l -> new Playback.Quality(height(l), URI.create(l)))
                .sorted(Comparator.comparingInt(Playback.Quality::height)).toList());
        return found.hls() == null ? playback : playback.withHls(URI.create(found.hls()));
    }

    @Override
    public void delete(String key) {
        ArvanApi arvan = api.getIfAvailable();
        if (arvan == null) {
            log.warn("video {} left on the host: the host is switched off", key);
            return;
        }
        try {
            arvan.deleteVideo(videoId(key));
        } catch (ArvanException e) {
            log.warn("could not delete video {} on ArvanCloud", key, e);
        }
    }

    @Override
    public void applyIpLock(boolean on) {
        ArvanApi arvan = arvan();
        int failed = 0;
        for (VideoTables.Channel channel : tables.channels()) {
            try {
                arvan.setIpLock(channel.channelId(), on);
            } catch (ArvanException e) {
                failed++;
                log.warn("could not change the IP lock of channel {}", channel.channelId(), e);
            }
        }
        if (failed > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, failed + " channels were not changed");
        }
    }

    private String channelOf(UUID ownerId, ArvanApi arvan) {
        synchronized (locks[Math.floorMod(ownerId.hashCode(), locks.length)]) {
            return tables.channelOf(ownerId).orElseGet(() -> {
                String title = channelTitle(ownerId);
                String id = arvan.createChannel(title, tables.ipLock());
                tables.saveChannel(ownerId, id, title);
                return id;
            });
        }
    }

    /** A channel made before the teacher had a profile, or before they renamed themselves, gets its right name now. */
    private void renameIfNeeded(UUID ownerId, String channelId, ArvanApi arvan) {
        String wanted = channelTitle(ownerId);
        if (tables.channel(ownerId).map(c -> !c.title().equals(wanted)).orElse(false)) {
            try {
                arvan.renameChannel(channelId, wanted);
                tables.saveChannelTitle(ownerId, wanted);
            } catch (ArvanException e) {
                log.warn("could not rename channel {}", channelId, e);
            }
        }
    }

    @Override
    public int syncChannelTitles() {
        ArvanApi arvan = arvan();
        int renamed = 0;
        int failed = 0;
        for (VideoTables.Channel channel : tables.channels()) {
            String wanted = channelTitle(channel.accountId());
            if (wanted.equals(channel.title())) {
                continue;
            }
            try {
                arvan.renameChannel(channel.channelId(), wanted);
                tables.saveChannelTitle(channel.accountId(), wanted);
                renamed++;
            } catch (ArvanException e) {
                failed++;
                log.warn("could not rename channel {}", channel.channelId(), e);
            }
        }
        if (failed > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, failed + " channels were not renamed");
        }
        return renamed;
    }

    private String channelTitle(UUID ownerId) {
        String name = profiles.byAccountIds(List.of(ownerId)).stream().findFirst()
                .map(UserProfile::getUsername).orElse(ownerId.toString().substring(0, 8));
        return "msi-" + (name.length() > 60 ? name.substring(0, 60) : name);
    }

    /** The highest quality; names look like h_360_50k.mp4. */
    static String best(List<String> links) {
        return links.stream().max(Comparator.comparingInt(ArvanVideoHost::height)).orElseThrow();
    }

    private static int height(String link) {
        Matcher m = HEIGHT.matcher(link);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static String videoId(String key) {
        return key.substring(PREFIX.length());
    }

    private ArvanApi arvan() {
        ArvanApi arvan = api.getIfAvailable();
        if (arvan == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "video host is not configured (ARVAN_API_KEY missing)");
        }
        return arvan;
    }

    /** The address the viewer reached us from; behind a proxy the server must be set to trust its forwarded header. */
    private static String viewerIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
                ? request.getRequest().getRemoteAddr() : null;
    }
}
