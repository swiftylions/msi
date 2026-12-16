package ir.msi.education;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** Videos go to Arvan only: with no key the upload is refused, and nothing is kept on our disk. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"msi.video.storage=arvan", "msi.arvan.api-key=", "msi.storage.dir=target/test-storage-nokey"})
class VideoHostMissingKeyTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void uploadIsRefusedWithoutAnArvanKey() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0937%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        var course = browser.post("/api/courses", "{\"title\":\"NoKey\",\"topics\":[\"مسترینگ\"],"
                + "\"type\":\"SHORT\",\"level\":\"BEGINNER\",\"tier\":\"GOLD\",\"description\":\"text\"}");
        assertThat(course.statusCode()).isEqualTo(201);
        String courseId = course.body().split("\"")[3];
        String lessonId = browser.post("/api/courses/" + courseId + "/lessons", "{\"title\":\"Intro\"}")
                .body().split("\"")[3];

        var upload = browser.putVideo("/api/courses/" + courseId + "/lessons/" + lessonId + "/video",
                TestBrowser.tinyMp4());
        assertThat(upload.statusCode()).isEqualTo(503);
        assertThat(jdbc.queryForObject("SELECT video_key FROM education.lesson WHERE id = ?::uuid", String.class,
                lessonId)).isNull();

        var mode = new TestBrowser(port).get("/api/site-mode");
        assertThat(mode.statusCode()).isEqualTo(200);
        assertThat(mode.body()).contains("\"video\":\"arvan\"", "\"videoReady\":false");
    }
}
