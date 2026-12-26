package ir.msi.identity.infrastructure;

import ir.msi.identity.application.SmsSender;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * sms.ir, "ارسال گروهی": POST /v1/send/bulk with the key in X-API-KEY (docs: apidocs.sms.ir). Free text is the only way
 * to let the owner edit the message; the Verify API takes its text from a template kept in the sms.ir panel.
 * Success is HTTP 200 with "status": 1. Not yet tried against the live service.
 */
@Component
@ConditionalOnProperty(name = "msi.sms.provider", havingValue = "smsir")
class SmsirSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(SmsirSender.class);

    private final RestClient client;
    private final String baseUrl;
    private final String apiKey;
    private final String lineNumber;

    SmsirSender(@Value("${msi.sms.smsir.base-url}") String baseUrl, @Value("${msi.sms.smsir.api-key}") String apiKey,
            @Value("${msi.sms.smsir.line-number}") String lineNumber) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey.strip();
        this.lineNumber = lineNumber.strip();
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public void send(String phone, String text) {
        if (apiKey.isEmpty() || !lineNumber.matches("\\d{1,20}")) {
            throw new SmsException("SMSIR_API_KEY and SMSIR_LINE_NUMBER must be set");
        }
        // +989123456789 -> 09123456789
        String mobile = "0" + phone.substring(3);
        var body = Map.of("lineNumber", Long.parseLong(lineNumber), "messageText", text, "mobiles", List.of(mobile));
        try {
            Map<?, ?> answer = client.post().uri(baseUrl + "/v1/send/bulk").header("X-API-KEY", apiKey)
                    .accept(MediaType.APPLICATION_JSON).contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(Map.class);
            if (answer == null || !Integer.valueOf(1).equals(answer.get("status"))) {
                // The key is never logged; the message text holds a code, so it is not either.
                log.warn("sms.ir refused a message: status={} message={}", answer == null ? null : answer.get("status"),
                        answer == null ? null : answer.get("message"));
                throw new SmsException("sms.ir did not accept the message");
            }
        } catch (RestClientException e) {
            log.warn("sms.ir request failed: {}", e.getClass().getSimpleName());
            throw new SmsException("sms.ir request failed", e);
        }
    }
}
