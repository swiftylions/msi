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
 * sms.ir sender. Verification codes use the approved panel template via POST /v1/send/verify.
 * The legacy bulk method remains available for any existing plain-text caller.
 */
@Component
@ConditionalOnProperty(name = "msi.sms.provider", havingValue = "smsir")
class SmsirSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(SmsirSender.class);
    private static final String VERIFY_PARAMETER = "OTP";

    private final RestClient client;
    private final String baseUrl;
    private final String apiKey;
    private final String lineNumber;
    private final int templateId;

    SmsirSender(@Value("${msi.sms.smsir.base-url}") String baseUrl,
            @Value("${msi.sms.smsir.api-key}") String apiKey,
            @Value("${msi.sms.smsir.line-number}") String lineNumber,
            @Value("${msi.sms.smsir.template-id}") int templateId) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey.strip();
        this.lineNumber = lineNumber.strip();
        this.templateId = templateId;
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    /** Existing free-text bulk path, retained for compatibility. */
    @Override
    public void send(String phone, String text) {
        if (apiKey.isEmpty() || !lineNumber.matches("\\d{1,20}")) {
            throw new SmsException("SMSIR_API_KEY and SMSIR_LINE_NUMBER must be set");
        }
        String mobile = "0" + phone.substring(3);
        var body = Map.of("lineNumber", Long.parseLong(lineNumber), "messageText", text, "mobiles", List.of(mobile));
        Map<?, ?> answer = post("/v1/send/bulk", body);
        requireSuccess(answer);
    }

    /** Uses sms.ir's approved template; its placeholder must be named OTP in the provider panel. */
    @Override
    public void sendVerification(String phone, String code, String renderedText) {
        if (apiKey.isEmpty() || templateId <= 0) {
            throw new SmsException("SMSIR_API_KEY and SMSIR_TEMPLATE_ID must be set");
        }
        // sms.ir Verify expects the Iranian mobile without the leading zero or +98.
        String mobile = phone.substring(3);
        var parameter = Map.of("name", VERIFY_PARAMETER, "value", code);
        var body = Map.of("mobile", mobile, "templateId", templateId, "parameters", List.of(parameter));
        Map<?, ?> answer = post("/v1/send/verify", body);
        requireSuccess(answer);
    }

    private Map<?, ?> post(String path, Map<String, ?> body) {
        try {
            Map<?, ?> answer = client.post().uri(baseUrl + path).header("X-API-KEY", apiKey)
                    .accept(MediaType.APPLICATION_JSON).contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(Map.class);
            if (answer == null) {
                throw new SmsException("sms.ir returned an empty response");
            }
            return answer;
        } catch (RestClientException e) {
            log.warn("sms.ir request failed: {}", e.getClass().getSimpleName());
            throw new SmsException("sms.ir request failed", e);
        }
    }

    private static void requireSuccess(Map<?, ?> answer) {
        if (!Integer.valueOf(1).equals(answer.get("status"))) {
            log.warn("sms.ir refused a message: status={} message={}", answer.get("status"), answer.get("message"));
            throw new SmsException("sms.ir did not accept the message");
        }
    }
}
