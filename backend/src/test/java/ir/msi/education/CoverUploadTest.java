package ir.msi.education;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CoverUploadTest {

    @LocalServerPort
    private int port;

    @Test
    void coverIsCheckedRequiredAndPrivateUntilPublished() throws Exception {
        TestBrowser teacher = signedIn();
        TestBrowser stranger = signedIn();
        var created = teacher.post("/api/courses", "{\"title\":\"Cover\",\"topics\":[\"مسترینگ\"],"
                + "\"type\":\"SHORT\",\"level\":\"BEGINNER\",\"tier\":\"GOLD\",\"description\":\"text\"}");
        var matcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(created.body());
        assertThat(matcher.find()).isTrue();
        String id = matcher.group(1);
        String upload = "/api/courses/" + id + "/cover";
        String view = "/api/catalog/" + id + "/cover";
        teacher.addLesson(id);
        assertThat(teacher.post("/api/my-courses/" + id + "/submit", "").statusCode()).isEqualTo(422);

        assertThat(teacher.putFile(upload, "image/png", "not an image".getBytes()).statusCode()).isEqualTo(415);
        assertThat(teacher.putFile(upload, "image/png", TestBrowser.png(640, 360)).statusCode()).isEqualTo(422);
        assertThat(teacher.putFile(upload, "image/png", TestBrowser.png(1280, 1280)).statusCode()).isEqualTo(422);
        // Nearly 16:9 is not 16:9.
        assertThat(teacher.putFile(upload, "image/png", TestBrowser.png(1366, 768)).statusCode()).isEqualTo(422);
        assertThat(stranger.putFile(upload, "image/png", TestBrowser.png(1280, 720)).statusCode()).isEqualTo(404);
        assertThat(teacher.putFile(upload, "image/png", TestBrowser.png(1280, 720)).statusCode()).isEqualTo(204);

        var stored = teacher.download(view, null);
        assertThat(stored.statusCode()).isEqualTo(200);
        // Stored as JPEG whatever was sent.
        assertThat(stored.body()).startsWith((byte) 0xFF, (byte) 0xD8);
        assertThat(stranger.download(view, null).statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).download(view, null).statusCode()).isEqualTo(404);

        teacher.ensureProfile();
        assertThat(teacher.post("/api/my-courses/" + id + "/submit", "").statusCode()).isEqualTo(204);
        assertThat(teacher.putFile(upload, "image/png", TestBrowser.png(1280, 720)).statusCode()).isEqualTo(409);
    }

    private TestBrowser signedIn() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String credentials = "{\"phone\":\"0938%07d\",\"password\":\"a-good-password\"}"
                .formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
