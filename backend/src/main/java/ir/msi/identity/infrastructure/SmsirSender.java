package ir.msi.identity.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/**
 * SMS.ir Verify API. The approved template is managed by SMS.ir; MSI supplies its dynamic values.
 * The provider-managed template must define the exact parameters: code and domain.
 */
@Component
@ConditionalOnProperty(name = "msi.sms.provider", havingValue = "smsir")
class SmsirSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(SmsirSender.class);
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String apiKey;
    private final int templateId;

    SmsirSender(@Value("${msi.sms.smsir.base-url}") String baseUrl,
            @Value("${msi.sms.smsir.api-key}") String apiKey,
            @Value("${msi.sms.smsir.template-id:0}") int templateId, ObjectMapper mapper) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey.strip();
        this.templateId = templateId;
        this.mapper = mapper;
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public void send(String phone, String text) {
        throw new SmsException("SMS.ir Verify requires code and domain values; call sendVerification");
    }

    @Override
    public void sendVerification(String phone, String code, String domain, String fallbackText) {
        if (apiKey.isEmpty()) {
            throw new SmsException("SMSIR_API_KEY must be set");
        }
        if (templateId <= 0) {
            throw new SmsException("SMSIR_TEMPLATE_ID must be set to an approved SMS.ir template ID");
        }
        if (code == null || !code.matches("[0-9]{5}")) {
            throw new SmsException("SMS.ir Verify requires a five-digit code");
        }
        if (domain == null || !domain.matches("[A-Za-z0-9.-]{1,253}")) {
            throw new SmsException("SMS.ir Verify requires a valid domain");
        }

        // Phone numbers are stored as +989...; SMS.ir Verify expects the national format 09...
        String mobile = "0" + phone.substring(3);
        var body = Map.of(
                "mobile", mobile,
                "templateId", templateId,
                "parameters", List.of(
                        Map.of("name", "code", "value", code),
                        Map.of("name", "domain", "value", domain)));

        try {
            String response = client.post().uri(baseUrl + "/v1/send/verify").header("X-API-KEY", apiKey)
                    .accept(MediaType.TEXT_PLAIN).contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(String.class);
            Map<?, ?> answer = response == null ? null : mapper.readValue(response, Map.class);
            if (answer == null || !Integer.valueOf(1).equals(answer.get("status"))) {
                log.warn("sms.ir Verify refused a message: status={} message={}",
                        answer == null ? null : answer.get("status"),
                        answer == null ? null : answer.get("message"));
                throw new SmsException("sms.ir did not accept the verification message");
            }
        } catch (JsonProcessingException e) {
            log.warn("sms.ir Verify returned an unreadable response");
            throw new SmsException("sms.ir Verify returned an unreadable response", e);
        } catch (HttpStatusCodeException e) {
            log.warn("sms.ir Verify HTTP error: status={} response={}",
                    e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new SmsException("sms.ir Verify request failed", e);
        } catch (RestClientException e) {
            log.warn("sms.ir Verify request failed: {}", e.getClass().getSimpleName());
            throw new SmsException("sms.ir Verify request failed", e);
        }
    }
}
