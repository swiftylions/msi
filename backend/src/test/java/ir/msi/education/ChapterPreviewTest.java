package ir.msi.education;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChapterPreviewTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void lessonsMoveBetweenChaptersAndOnlyPublishedPreviewsAreFree() throws Exception {
        TestBrowser owner = signedIn("OWNER");
        TestBrowser stranger = signedIn(null);
        String course = id(owner.post("/api/courses", "{\"title\":\"Chapters\",\"topics\":[\"مسترینگ\"],"
                + "\"type\":\"SHORT\",\"level\":\"BEGINNER\",\"tier\":\"GOLD\",\"description\":\"text\"}").body());
        String base = "/api/courses/" + course;
        String free = owner.addLesson(course);
        String paid = owner.addLesson(course);
        String first = id(owner.get("/api/my-courses/" + course).body().split("\"chapters\":")[1]);
        String second = id(owner.post(base + "/chapters", "{\"title\":\"Second\"}").body());
        assertThat(stranger.post(base + "/chapters", "{\"title\":\"x\"}").statusCode()).isEqualTo(404);

        String arranged = "{\"chapters\":[{\"id\":\"%s\",\"lessonIds\":[\"%s\"]},{\"id\":\"%s\",\"lessonIds\":[\"%s\"]}]}"
                .formatted(second, free, first, paid);
        assertThat(owner.put(base + "/outline", arranged).statusCode()).isEqualTo(204);
        assertThat(owner.delete(base + "/chapters/" + first).statusCode()).isEqualTo(409);
        assertThat(owner.put(base + "/lessons/" + free, "{\"title\":\"Free one\",\"preview\":true}").statusCode())
                .isEqualTo(204);

        String watch = "/api/catalog/" + course + "/lessons/";
        TestBrowser visitor = new TestBrowser(port);
        // Not even a preview before publication.
        assertThat(visitor.download(watch + free + "/preview", null).statusCode()).isEqualTo(404);
        owner.addCover(course);
        assertThat(owner.post("/api/my-courses/" + course + "/submit", "").statusCode()).isEqualTo(204);
        assertThat(owner.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);

        assertThat(visitor.download(watch + free + "/preview", null).statusCode()).isEqualTo(200);
        assertThat(visitor.download(watch + paid + "/preview", null).statusCode()).isEqualTo(404);
        assertThat(visitor.download("/api/lessons/" + paid + "/video", null).statusCode()).isEqualTo(401);
        String page = visitor.get("/api/catalog/" + course).body();
        assertThat(page).contains("\"title\":\"Second\"", "Free one", "\"preview\":true").doesNotContain("videoName", "video.mp4");
        assertThat(page.indexOf("Second")).isLessThan(page.indexOf("Intro"));
    }

    private static String id(String json) {
        var matcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(json);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private TestBrowser signedIn(String staffRole) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0939%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (staffRole != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    staffRole, "+98939%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
