package ir.msi.identity;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProfileFlowTest {

    @LocalServerPort
    private int port;

    private final String username = "u" + ThreadLocalRandom.current().nextInt(100_000_000);

    @Test
    void createEditAndShowPublicly() throws Exception {
        TestBrowser owner = signedIn();
        assertThat(owner.get("/api/profile").statusCode()).isEqualTo(404);

        assertThat(owner.put("/api/profile", profile(username.toUpperCase(), "Sara", "first")).statusCode())
                .isEqualTo(204);
        assertThat(owner.put("/api/profile", profile(username, "Sara N", "second")).statusCode()).isEqualTo(204);
        assertThat(owner.put("/api/profile", profile(username + "x", "Sara N", "")).statusCode()).isEqualTo(422);

        var visitor = new TestBrowser(port).get("/api/profiles/" + username);
        assertThat(visitor.statusCode()).isEqualTo(200);
        assertThat(visitor.body()).contains("Sara N", "second").doesNotContain("+98", "phone", "accountId");
    }

    @Test
    void usernameIsUniqueAndReservedNamesAreRefused() throws Exception {
        assertThat(signedIn().put("/api/profile", profile(username, "First", "")).statusCode()).isEqualTo(204);

        TestBrowser second = signedIn();
        assertThat(second.put("/api/profile", profile(username, "Second", "")).statusCode()).isEqualTo(409);
        assertThat(second.put("/api/profile", profile("admin", "Second", "")).statusCode()).isEqualTo(400);
        assertThat(second.put("/api/profile", profile("ab", "Second", "")).statusCode()).isEqualTo(400);
        assertThat(second.put("/api/profile", profile(username + "y", " ", "")).statusCode()).isEqualTo(400);
    }

    @Test
    void anonymousVisitorsCanOnlyReadPublicProfiles() throws Exception {
        TestBrowser visitor = new TestBrowser(port);
        assertThat(visitor.get("/api/profile").statusCode()).isEqualTo(401);
        assertThat(visitor.put("/api/profile", profile(username, "Nobody", "")).statusCode()).isEqualTo(401);
        assertThat(visitor.get("/api/profiles/" + username).statusCode()).isEqualTo(404);
    }

    private TestBrowser signedIn() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String credentials = "{\"phone\":\"0935%07d\",\"password\":\"a-good-password\"}"
                .formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }

    private static String profile(String username, String displayName, String bio) {
        return "{\"username\":\"%s\",\"displayName\":\"%s\",\"bio\":\"%s\"}".formatted(username, displayName, bio);
    }
}
