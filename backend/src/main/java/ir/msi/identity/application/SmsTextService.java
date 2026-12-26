package ir.msi.identity.application;

import java.net.URI;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** The texts of the SMS we send. The owner edits them; {code} and {domain} are filled in at sending time. */
@Service
public class SmsTextService {

    public static final String VERIFY = "VERIFY";
    private static final int MAX_LENGTH = 300;
    private static final Pattern TOKEN = Pattern.compile("\\{[^{}]*}");
    private static final Pattern AUTOFILL_LINE = Pattern.compile("(?m)^@\\{domain} #\\{code}\\s*$");

    public record Current(String body, String sample, boolean autofill, String domain, int maxLength, String provider, int templateId) {
    }

    private final JdbcClient jdbc;
    private final String domain;
    private final String provider;
    private final int templateId;

    SmsTextService(JdbcClient jdbc, @Value("${msi.payment.public-url}") String publicUrl,
            @Value("${msi.sms.provider}") String provider,
            @Value("${msi.sms.smsir.template-id:0}") int templateId) {
        this.jdbc = jdbc;
        this.provider = provider;
        this.templateId = templateId;
        String host = URI.create(publicUrl).getHost();
        this.domain = host == null ? "localhost" : host;
    }

    public Current current() {
        String body = body(VERIFY);
        return new Current(body, render(body, "12345"), AUTOFILL_LINE.matcher(body).find(), domain, MAX_LENGTH, provider, templateId);
    }

    public String domain() {
        return domain;
    }

    public String renderVerify(String code) {
        return render(body(VERIFY), code);
    }

    /** Refuses a text without {code}, with an unknown {word}, or too long, so a message can never go out without its code. */
    public void saveVerify(String text) {
        String body = text == null ? "" : text.replace("\r\n", "\n").strip();
        if (body.isEmpty() || body.length() > MAX_LENGTH) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "text length");
        }
        if (!body.contains("{code}")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "missing {code}");
        }
        var tokens = TOKEN.matcher(body);
        while (tokens.find()) {
            if (!tokens.group().equals("{code}") && !tokens.group().equals("{domain}")) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "unknown " + tokens.group());
            }
        }
        jdbc.sql("UPDATE identity.sms_text SET body = :b, changed_at = now() WHERE name = :n")
                .param("b", body).param("n", VERIFY).update();
    }

    private String body(String name) {
        return jdbc.sql("SELECT body FROM identity.sms_text WHERE name = :n").param("n", name)
                .query(String.class).single();
    }

    private String render(String body, String code) {
        return body.replace("{code}", code).replace("{domain}", domain);
    }
}
