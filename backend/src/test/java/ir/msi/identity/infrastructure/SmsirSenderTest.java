package ir.msi.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import ir.msi.identity.application.SmsSender;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The sender against a small server that answers the way SMS.ir does (text/plain JSON, errors in the body). */
class SmsirSenderTest {

    private HttpServer server;
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> key = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private volatile int http = 200;
    private volatile String answer = "{\"status\":1,\"message\":\"موفق\",\"data\":{\"messageId\":1,\"cost\":1.0}}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            key.set(exchange.getRequestHeaders().getFirst("X-API-KEY"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(http, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private SmsirSender sender(String param) {
        return new SmsirSender("http://127.0.0.1:" + server.getAddress().getPort(), " the-key ", 137648, param);
    }

    @Test
    void sendsTheTemplateIdAndTheCodeUnderTheTemplatesVariableName() {
        sender("#Code#").sendVerification("+989123456789", "48151", "ignored");
        assertThat(path.get()).isEqualTo("POST /v1/send/verify");
        assertThat(key.get()).isEqualTo("the-key");
        assertThat(body.get()).contains("\"mobile\":\"09123456789\"", "\"templateId\":137648",
                "\"name\":\"Code\"", "\"value\":\"48151\"");
    }

    @Test
    void aRefusalCarriesSmsIrsStatusAndMessageWhetherItComesWithHttp200Or400() {
        answer = "{\"status\":116,\"message\":\"نام پارامتر یافت نشد\",\"data\":null}";
        assertThatThrownBy(() -> sender("OTP").sendVerification("+989123456789", "48151", ""))
                .isInstanceOf(SmsSender.SmsException.class).hasMessageContaining("status 116")
                .hasMessageContaining("نام پارامتر یافت نشد").hasMessageNotContaining("48151");
        http = 400;
        assertThatThrownBy(() -> sender("OTP").sendVerification("+989123456789", "48151", ""))
                .isInstanceOf(SmsSender.SmsException.class).hasMessageContaining("http 400")
                .hasMessageContaining("status 116");
    }

    @Test
    void anAnswerThatIsNotJsonIsAFailureNotASuccess() {
        answer = "<html>gateway error</html>";
        assertThatThrownBy(() -> sender("OTP").sendVerification("+989123456789", "48151", ""))
                .isInstanceOf(SmsSender.SmsException.class);
    }

    @Test
    void withoutAKeyNothingIsSent() {
        var noKey = new SmsirSender("http://127.0.0.1:" + server.getAddress().getPort(), "", 137648, "OTP");
        assertThatThrownBy(() -> noKey.sendVerification("+989123456789", "48151", ""))
                .isInstanceOf(SmsSender.SmsException.class);
        assertThat(path.get()).isNull();
    }
}
