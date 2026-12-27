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
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * SMS.ir Verify API: POST /v1/send/verify with the key in X-API-KEY. The text is an approved template kept in the
 * SMS.ir panel; we send the template id and the code under the template's variable name (written without the # signs).
 * SMS.ir answers {"status":1,"message":"...","data":{"messageId":..,"cost":..}}; any other status is a refusal, and
 * its message says why. A refusal is also what an HTTP 4xx body carries, so both are read the same way.
 */
@Component
@ConditionalOnProperty(name = "msi.sms.provider", havingValue = "smsir")
class SmsirSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(SmsirSender.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient client;
    private final String baseUrl;
    private final String apiKey;
    private final int templateId;
    private final String otpParam;

    SmsirSender(@Value("${msi.sms.smsir.base-url}") String baseUrl, @Value("${msi.sms.smsir.api-key}") String apiKey,
            @Value("${msi.sms.smsir.template-id}") int templateId,
            @Value("${msi.sms.smsir.otp-param}") String otpParam) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey.strip();
        this.templateId = templateId;
        this.otpParam = otpParam.strip().replace("#", "");
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public void send(String phone, String text) {
        throw new SmsException("SMS.ir Verify sends a template, not free text");
    }

    @Override
    public void sendVerification(String phone, String code, String renderedText) {
        if (apiKey.isEmpty()) {
            throw new SmsException("SMSIR_API_KEY is not set");
        }
        if (templateId <= 0) {
            throw new SmsException("SMSIR_TEMPLATE_ID must be the id of an approved template");
        }
        if (code == null || !code.matches("[0-9]{5}")) {
            throw new SmsException("SMS.ir Verify needs a five-digit code");
        }
        String mobile = "0" + phone.substring(3); // +989123456789 -> 09123456789
        var body = Map.of("mobile", mobile, "templateId", templateId,
                "parameters", List.of(Map.of("name", otpParam, "value", code)));
        String answer;
        try {
            // SMS.ir answers text/plain whatever it is asked for, so the body is read as text and parsed here.
            answer = client.post().uri(baseUrl + "/v1/send/verify").header("X-API-KEY", apiKey)
                    .accept(MediaType.ALL).contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(String.class);
        } catch (HttpStatusCodeException e) {
            throw refused(e.getStatusCode().value(), e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            log.warn("sms.ir could not be reached: {}", e.getClass().getSimpleName());
            throw new SmsException("sms.ir could not be reached: " + e.getClass().getSimpleName(), e);
        }
        JsonNode node;
        try {
            node = JSON.readTree(answer == null ? "" : answer);
        } catch (JacksonException e) {
            log.warn("sms.ir answered with something that is not JSON");
            throw new SmsException("sms.ir answered with something unreadable", e);
        }
        if (node.path("status").asInt(-1) != 1) {
            throw refused(200, answer, null);
        }
    }

    /** The code is never logged; sms.ir's own status and message are, since they say what to fix. */
    private SmsException refused(int http, String raw, Exception cause) {
        int status = -1;
        String message = "";
        try {
            JsonNode node = JSON.readTree(raw == null ? "" : raw);
            status = node.path("status").asInt(-1);
            message = node.path("message").asString("");
        } catch (JacksonException ignored) {
            // The body was not JSON; the HTTP status alone is reported.
        }
        log.warn("sms.ir refused a message: http={} status={} message={}", http, status, message);
        return new SmsException("sms.ir refused: http " + http + ", status " + status + (message.isBlank() ? "" : ", " + message), cause);
    }
}
