package ir.msi.identity.web;

import ir.msi.identity.application.SmsTextService;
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

    private final SmsTextService texts;

    SmsTextController(SmsTextService texts) {
        this.texts = texts;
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
