package ir.msi.paymentfinance.infrastructure;

import ir.msi.paymentfinance.application.PaymentGateway;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stands in for the bank until there is a terminal. Anyone who reaches its page "pays" without money, so it must be
 * switched on explicitly and never on a public site. Everything is forgotten on restart.
 */
@Component
@ConditionalOnProperty(name = "msi.payment.gateway", havingValue = "mock")
public class MockSepGateway implements PaymentGateway {

    public record Session(long amountRial, String resNum, String redirectUrl) {
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, Long> paid = new ConcurrentHashMap<>();
    private final String publicUrl;

    public MockSepGateway(@Value("${msi.payment.public-url}") String publicUrl) {
        this.publicUrl = publicUrl;
    }

    @Override
    public String name() {
        return "MOCK";
    }

    @Override
    public String requestToken(long amountRial, String resNum, String redirectUrl, String cellNumber) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(amountRial, resNum, redirectUrl));
        return token;
    }

    @Override
    public String paymentUrl(String token) {
        return publicUrl + "/checkout/mock-bank?token=" + token;
    }

    @Override
    public Verification verify(String refNum) {
        Long amount = paid.get(refNum);
        return amount == null
                ? new Verification(false, -2, "not found", 0)
                : new Verification(true, 0, "OK", amount);
    }

    @Override
    public Optional<String> payInstantly(String token) {
        return pay(token);
    }

    public Optional<Session> session(String token) {
        return Optional.ofNullable(sessions.get(token));
    }

    /** The mock bank takes the money and hands out a reference. A token pays once. */
    public Optional<String> pay(String token) {
        Session session = sessions.remove(token);
        if (session == null) {
            return Optional.empty();
        }
        String refNum = "MOCK-" + UUID.randomUUID();
        paid.put(refNum, session.amountRial());
        return Optional.of(refNum);
    }
}
