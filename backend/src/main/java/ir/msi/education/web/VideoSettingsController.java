package ir.msi.education.web;

import ir.msi.education.application.VideoSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Owner only (see SecurityConfig). */
@RestController
class VideoSettingsController {

    record Change(@NotNull Boolean ipLock) {
    }

    private final VideoSettings settings;

    VideoSettingsController(VideoSettings settings) {
        this.settings = settings;
    }

    @GetMapping("/api/admin/video-settings")
    VideoSettings.Current current() {
        return settings.current();
    }

    /** Renames Arvan channels to match their owners; answers how many changed. */
    @PostMapping("/api/admin/video-settings/channel-names")
    java.util.Map<String, Integer> channelNames() {
        return java.util.Map.of("renamed", settings.syncChannelTitles());
    }

    @PutMapping("/api/admin/video-settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@Valid @RequestBody Change body) {
        settings.setIpLock(body.ipLock());
    }
}
