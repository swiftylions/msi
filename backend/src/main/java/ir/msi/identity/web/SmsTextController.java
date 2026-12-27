package ir.msi.identity.web;

import ir.msi.identity.application.SmsSender;
import ir.msi.identity.application.SmsTextService;
import ir.msi.identity.domain.PhoneNumber;
import java.security.SecureRandom;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The text of the verification SMS. Owner only (see SecurityConfig). */
@RestController
class SmsTextController {

    record Change(@NotNull String body) {
    }

    record Test(@NotBlank String phone) {
    }

    private final SmsTextService texts;
    private final SmsSender sender;
    private final SecureRandom random = new SecureRandom();

    SmsTextController(SmsTextService texts, SmsSender sender) {
        this.texts = texts;
        this.sender = sender;
    }

    /**
     * Sends one real code to a number, so the owner can see at once whether sms.ir accepts it. The answer says why
     * not (sms.ir's own status and message); nothing is stored and no one's limit is used.
     */
    @PostMapping("/api/admin/sms-text/test")
    Map<String, Object> test(@Valid @RequestBody Test body) {
        String phone = PhoneNumber.normalize(body.phone())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "phone"));
        String code = "%05d".formatted(random.nextInt(100_000));
        try {
            sender.sendVerification(phone, code, texts.renderVerify(code));
            return Map.of("sent", true);
        } catch (SmsSender.SmsException e) {
            return Map.of("sent", false, "detail", String.valueOf(e.getMessage()));
        }
    }

    @GetMapping("/api/admin/sms-text")
    SmsTextService.Current current() {
        return texts.current();
    }

    @PutMapping("/api/admin/sms-text")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@Valid @RequestBody Change body) {
        texts.saveVerify(body.body());
    }
}
