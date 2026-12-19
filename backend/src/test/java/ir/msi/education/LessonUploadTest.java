package ir.msi.education;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"msi.storage.dir=target/test-storage", "msi.storage.max-video-size=1KB"})
class LessonUploadTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void uploadIsStoredUnderTheOwnerAndOnlyTheyAndReviewersCanWatch() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser stranger = signedIn(null);
        String course = create(teacher);
        teacher.addCover(course);
        String lesson = teacher.addLesson(course);
        String video = "/api/lessons/" + lesson + "/video";

        String key = jdbc.queryForObject("SELECT video_key FROM education.lesson WHERE id = ?::uuid",
                String.class, lesson);
        assertThat(key).startsWith("users/").contains("/courses/" + course + "/videos/");
        assertThat(Files.exists(Path.of("target/test-storage", key))).isTrue();

        assertThat(teacher.download(video, null).body()).isEqualTo(TestBrowser.tinyMp4());
        var part = teacher.download(video, "bytes=4-7");
        assertThat(part.statusCode()).isEqualTo(206);
        assertThat(new String(part.body())).isEqualTo("ftyp");

        // A draft is private, even from reviewers.
        assertThat(admin.download(video, null).statusCode()).isEqualTo(404);
        assertThat(stranger.download(video, null).statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).download(video, null).statusCode()).isEqualTo(401);

        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "").statusCode()).isEqualTo(204);
        assertThat(admin.download(video, null).statusCode()).isEqualTo(200);
        assertThat(stranger.download(video, null).statusCode()).isEqualTo(404);
        String upload = "/api/courses/" + course + "/lessons/" + lesson;
        assertThat(teacher.putVideo(upload + "/video", TestBrowser.tinyMp4()).statusCode()).isEqualTo(409);
        assertThat(teacher.delete(upload).statusCode()).isEqualTo(409);
    }

    @Test
    void refusesBadFilesAndOtherPeoplesLessonsAndRemovesDeletedFiles() throws Exception {
        TestBrowser teacher = signedIn(null);
        String course = create(teacher);
        String lesson = teacher.addLesson(course);
        String base = "/api/courses/" + course + "/lessons/" + lesson;

        assertThat(teacher.putVideo(base + "/video", "<html>not a video</html>".getBytes()).statusCode())
                .isEqualTo(415);
        byte[] big = Arrays.copyOf(TestBrowser.tinyMp4(), 4096);
        assertThat(teacher.putVideo(base + "/video", big).statusCode()).isEqualTo(413);
        TestBrowser stranger = signedIn(null);
        assertThat(stranger.putVideo(base + "/video", TestBrowser.tinyMp4()).statusCode()).isEqualTo(404);
        assertThat(stranger.delete(base).statusCode()).isEqualTo(404);

        String key = jdbc.queryForObject("SELECT video_key FROM education.lesson WHERE id = ?::uuid",
                String.class, lesson);
        assertThat(teacher.delete(base).statusCode()).isEqualTo(204);
        assertThat(Files.exists(Path.of("target/test-storage", key))).isFalse();
    }

    @Test
    void lessonsCanBeRenamedAndReordered() throws Exception {
        TestBrowser teacher = signedIn(null);
        String course = create(teacher);
        String first = teacher.addLesson(course);
        String second = teacher.addLesson(course);
        String base = "/api/courses/" + course;

        assertThat(teacher.put(base + "/lessons/" + second, "{\"title\":\"Renamed\"}").statusCode())
                .isEqualTo(204);
        String chapter = teacher.get("/api/my-courses/" + course).body()
                .split("\"chapters\":\\[\\{\"id\":\"")[1].substring(0, 36);
        String order = outline(chapter, second, first);
        assertThat(teacher.put(base + "/outline", order).statusCode()).isEqualTo(204);
        String body = teacher.get("/api/my-courses/" + course).body();
        assertThat(body.indexOf(second)).isLessThan(body.indexOf(first));
        assertThat(body).contains("Renamed");

        String incomplete = outline(chapter, first);
        assertThat(teacher.put(base + "/outline", incomplete).statusCode()).isEqualTo(400);
        assertThat(signedIn(null).put(base + "/outline", order).statusCode()).isEqualTo(404);
        String unknown = "{\"title\":\"x\",\"topics\":[\"nope\"],\"type\":\"SHORT\","
                + "\"level\":\"BEGINNER\",\"description\":\"\"}";
        assertThat(teacher.put(base, unknown).statusCode()).isEqualTo(400);
    }

    @Test
    void categoriesArePublicAndGrouped() throws Exception {
        var response = new TestBrowser(port).get("/api/categories");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"categories\":[", "مسترینگ");
    }

    private static String create(TestBrowser browser) throws Exception {
        var response = browser.post("/api/courses", "{\"title\":\"Upload\",\"topics\":[\"مسترینگ\"],"
                + "\"type\":\"SHORT\",\"level\":\"BEGINNER\",\"tier\":\"GOLD\",\"description\":\"text\"}");
        assertThat(response.statusCode()).isEqualTo(201);
        return response.body().split("\"")[3];
    }

    private static String outline(String chapter, String... lessonIds) {
        return "{\"chapters\":[{\"id\":\"%s\",\"lessonIds\":[\"%s\"]}]}"
                .formatted(chapter, String.join("\",\"", lessonIds));
    }

    private TestBrowser signedIn(String staffRole) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0938%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (staffRole != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    staffRole, "+98938%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
