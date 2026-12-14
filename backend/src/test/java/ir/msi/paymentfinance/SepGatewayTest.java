package ir.msi.paymentfinance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import ir.msi.paymentfinance.application.PaymentGateway.GatewayException;
import ir.msi.paymentfinance.application.PaymentGateway.Verification;
import ir.msi.paymentfinance.infrastructure.SepGateway;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The bank is a tiny local server here: this checks what we send and how we read the answer. */
class SepGatewayTest {

    private final AtomicReference<String> sent = new AtomicReference<>();
    private HttpServer bank;

    private SepGateway gateway(String answer) throws IOException {
        bank = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        bank.createContext("/", exchange -> {
            sent.set(exchange.getRequestURI().getPath() + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        bank.start();
        return new SepGateway("http://127.0.0.1:" + bank.getAddress().getPort(), "1234");
    }

    @AfterEach
    void stop() {
        bank.stop(0);
    }

    @Test
    void asksForATokenInRial() throws IOException {
        SepGateway gateway = gateway("{\"status\":1,\"token\":\"abc\"}");
        assertThat(gateway.requestToken(13_200_000, "res-1", "https://msi.example/back", "+989120000000"))
                .isEqualTo("abc");
        assertThat(sent.get()).startsWith("/onlinepg/onlinepg ")
                .contains("\"action\":\"token\"", "\"TerminalId\":\"1234\"", "\"Amount\":13200000",
                        "\"ResNum\":\"res-1\"");
        assertThat(gateway.paymentUrl("abc")).endsWith("/OnlinePG/SendToken?token=abc");
    }

    @Test
    void aRefusedTokenIsAnError() throws IOException {
        SepGateway gateway = gateway("{\"status\":-1,\"errorCode\":\"5\",\"errorDesc\":\"no\"}");
        assertThatThrownBy(() -> gateway.requestToken(1, "r", "u", "c")).isInstanceOf(GatewayException.class);
    }

    @Test
    void readsTheAmountTheBankConfirms() throws IOException {
        SepGateway gateway = gateway("""
                {"Success":true,"ResultCode":0,"ResultDescription":"ok","TransactionDetail":{"OrginalAmount":13200000}}
                """);
        assertThat(gateway.verify("ref")).isEqualTo(new Verification(true, 0, "ok", 13_200_000));
        assertThat(sent.get()).contains("\"RefNum\":\"ref\"", "\"TerminalNumber\":1234");
    }
}
