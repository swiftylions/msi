package ir.msi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Which pretend or real parts are switched on. No secrets; the site shows a banner when payment is not real. */
@RestController
@Component
class SiteModeController implements ApplicationRunner {

    record Mode(String payment, String video, boolean videoReady) {
    }

    private static final Logger log = LoggerFactory.getLogger(SiteModeController.class);

    private final Mode mode;

    SiteModeController(@Value("${msi.payment.gateway}") String payment, @Value("${msi.video.storage}") String video,
            @Value("${msi.arvan.api-key:}") String arvanKey) {
        this.mode = new Mode(payment, video, !"arvan".equals(video) || !arvanKey.isBlank());
    }

    @GetMapping("/api/site-mode")
    Mode mode() {
        return mode;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Payment gateway: {} | Video storage: {}{}", mode.payment().toUpperCase(), mode.video(),
                mode.videoReady() ? "" : " (NO ARVAN_API_KEY: video uploads are refused)");
    }
}
