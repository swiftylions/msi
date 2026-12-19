package ir.msi.identity;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import ir.msi.identity.infrastructure.UserAccountRepository;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Drives a real server with a cookie jar, the way a browser does, including CSRF. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserAccountRepository accounts;

    private TestBrowser browser;
    private final String phone = "0912%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));

    @Test
    void registerLoginAndLogout() throws Exception {
        assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);

        assertThat(post("/api/auth/register", credentials("a-good-password")).statusCode()).isEqualTo(201);
        assertThat(post("/api/auth/register", credentials("another-password")).statusCode()).isEqualTo(409);
        assertThat(post("/api/auth/login", credentials("wrong-password")).statusCode()).isEqualTo(401);
        assertThat(post("/api/auth/login", credentials("a-good-password")).statusCode()).isEqualTo(204);

        String stored = "+98" + phone.substring(1);
        assertThat(accounts.findByPhone(stored).orElseThrow().getId().version()).isEqualTo(7);

        HttpResponse<String> me = get("/api/auth/me");
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(me.body()).contains("+98" + phone.substring(1)).contains("\"USER\"");

        assertThat(post("/api/auth/logout", "").statusCode()).isEqualTo(204);
        assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);
    }

    @Test
    void rejectsPostWithoutCsrfToken() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(browser.uri("/api/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(credentials("a-good-password")))
                .build();
        // Anonymous requests rejected by CSRF are answered with 401.
        assertThat(HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isIn(401, 403);
    }

    @Test
    void validatesInput() throws Exception {
        assertThat(post("/api/auth/register", credentials("short")).statusCode()).isEqualTo(400);
        assertThat(post("/api/auth/register", credentials("ر".repeat(40))).statusCode()).isEqualTo(400);
        assertThat(post("/api/auth/register", "{\"phone\":\"123\",\"password\":\"a-good-password\"}").statusCode())
                .isEqualTo(400);
    }

    @Test
    void blocksRepeatedGuessing() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(post("/api/auth/login", credentials("wrong-password")).statusCode()).isEqualTo(401);
        }
        assertThat(post("/api/auth/login", credentials("wrong-password")).statusCode()).isEqualTo(429);
    }

    @BeforeEach
    void openBrowser() {
        browser = new TestBrowser(port);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return browser.get(path);
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        return browser.post(path, json);
    }

    private String credentials(String password) {
        return "{\"phone\":\"%s\",\"password\":\"%s\"}".formatted(phone, password);
    }
}
