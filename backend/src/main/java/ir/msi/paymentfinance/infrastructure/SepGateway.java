package ir.msi.paymentfinance.infrastructure;

import ir.msi.paymentfinance.application.PaymentGateway;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Saman Electronic Payment (SEP). Not yet tried against the bank: there is no terminal. Check every field against the
 * document that comes with the contract before switching this on.
 */
@Component
@ConditionalOnProperty(name = "msi.payment.gateway", havingValue = "sep")
public class SepGateway implements PaymentGateway {

    private final RestClient http;
    private final String baseUrl;
    private final String terminalId;

    public SepGateway(@Value("${msi.payment.sep.base-url}") String baseUrl,
            @Value("${msi.payment.sep.terminal-id}") String terminalId) {
        if (terminalId.isBlank()) {
            throw new IllegalStateException("msi.payment.sep.terminal-id is required");
        }
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().requestFactory(factory).build();
        this.baseUrl = baseUrl;
        this.terminalId = terminalId;
    }

    @Override
    public String name() {
        return "SEP";
    }

    @Override
    public String requestToken(long amountRial, String resNum, String redirectUrl, String cellNumber) {
        var body = new LinkedHashMap<String, Object>();
        body.put("action", "token");
        body.put("TerminalId", terminalId);
        body.put("Amount", amountRial);
        body.put("ResNum", resNum);
        body.put("RedirectUrl", redirectUrl);
        body.put("CellNumber", cellNumber);
        Map<?, ?> answer = post("/onlinepg/onlinepg", body);
        if (number(answer, "status") != 1 || !(answer.get("token") instanceof String token) || token.isBlank()) {
            throw new GatewayException("token refused: " + answer.get("errorCode") + " " + answer.get("errorDesc"));
        }
        return token;
    }

    @Override
    public String paymentUrl(String token) {
        return baseUrl + "/OnlinePG/SendToken?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    @Override
    public Verification verify(String refNum) {
        var body = new LinkedHashMap<String, Object>();
        body.put("RefNum", refNum);
        body.put("TerminalNumber", Long.parseLong(terminalId));
        Map<?, ?> answer = post("/verifyTxnRandomSessionkey/ipg/VerifyTransaction", body);
        if (!(answer.get("Success") instanceof Boolean success) || !(answer.get("ResultCode") instanceof Number code)) {
            throw new GatewayException("unreadable verify answer");
        }
        long amount = answer.get("TransactionDetail") instanceof Map<?, ?> detail ? number(detail, "OrginalAmount") : 0;
        return new Verification(success, code.intValue(), String.valueOf(answer.get("ResultDescription")), amount);
    }

    private Map<?, ?> post(String path, Map<String, Object> body) {
        try {
            Map<?, ?> answer = http.post()
                    .uri(baseUrl + path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (answer == null) {
                throw new GatewayException("empty answer");
            }
            return answer;
        } catch (RestClientException e) {
            throw new GatewayException("gateway call failed", e);
        }
    }

    private static long number(Map<?, ?> map, String key) {
        return map.get(key) instanceof Number n ? n.longValue() : 0;
    }
}
