package ir.msi.identity.infrastructure;

import ir.msi.identity.application.SmsSender;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** For tests and development: keeps what would have been sent. Never use in production. */
@Component
@ConditionalOnProperty(name = "msi.sms.provider", havingValue = "fake")
public class FakeSmsSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(FakeSmsSender.class);

    public record Sent(String phone, String text) {
    }

    public final List<Sent> sent = new CopyOnWriteArrayList<>();
    /** When true the next sends fail, to test the failure path. */
    public volatile boolean failing;

    @Override
    public void send(String phone, String text) {
        if (failing) {
            throw new SmsException("fake sender is failing");
        }
        sent.add(new Sent(phone, text));
        log.info("FAKE SMS to {}: {}", phone, text);
    }
}
