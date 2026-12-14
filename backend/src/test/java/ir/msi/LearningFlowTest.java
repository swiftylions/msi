package ir.msi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LearningFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    private record User(TestBrowser browser, String phone) {
    }

    @Test
    void onlyGrantedAccountsWatchAndTheirProgressIsKept() throws Exception {
        User admin = signedIn("ADMIN");
        User teacher = signedIn(null);
        User student = signedIn(null);
        User stranger = signedIn(null);

        var created = teacher.browser().post("/api/courses", """
                {"title":"Learning flow","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        teacher.browser().addCover(course);
        String lesson = teacher.browser().addLesson(course);
        String grant = "{\"phone\":\"%s\",\"courseId\":\"%s\"}".formatted(student.phone(), course);

        // The teacher watches their own course even as a draft, without buying it.
        String own = "/api/learn/" + course + "/lessons/" + lesson + "/video";
        assertThat(teacher.browser().get(own).statusCode()).isEqualTo(200);
        assertThat(student.browser().get(own).statusCode()).isEqualTo(404);
        // Staff oversee everything.
        assertThat(admin.browser().get(own).statusCode()).isEqualTo(200);
        assertThat(signedIn("OWNER").browser().get(own).statusCode()).isEqualTo(200);
        assertThat(signedIn("SUPPORT").browser().get(own).statusCode()).isEqualTo(404);

        // Not before it is published.
        assertThat(admin.browser().post("/api/admin/access", grant).statusCode()).isEqualTo(422);
        assertThat(teacher.browser().post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(admin.browser().post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);

        String learn = "/api/learn/" + course;
        String video = learn + "/lessons/" + lesson + "/video";
        String progress = learn + "/lessons/" + lesson + "/progress";
        assertThat(student.browser().get(video).statusCode()).isEqualTo(404);
        assertThat(student.browser().post("/api/admin/access", grant).statusCode()).isEqualTo(403);
        assertThat(admin.browser().post("/api/admin/access", grant).statusCode()).isEqualTo(204);
        assertThat(admin.browser().post("/api/admin/access", grant).statusCode()).isEqualTo(409);

        assertThat(student.browser().get(video).statusCode()).isEqualTo(200);
        assertThat(student.browser().get(learn + "/cover").statusCode()).isEqualTo(200);
        assertThat(stranger.browser().get(video).statusCode()).isEqualTo(404);
        assertThat(stranger.browser().put(progress, "{\"positionSeconds\":0,\"ended\":false}").statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).get(video).statusCode()).isEqualTo(401);

        assertThat(student.browser().put(progress, "{\"positionSeconds\":-1,\"ended\":false}").statusCode()).isEqualTo(400);
        assertThat(student.browser().put(progress, "{\"positionSeconds\":0,\"ended\":true}").statusCode())
                .isEqualTo(204);
        assertThat(student.browser().get("/api/learn").body()).contains(course, "\"percent\":100");

        // Archiving ends the sale, not the student's access.
        assertThat(teacher.browser().post("/api/courses/" + course + "/archive", "").statusCode()).isEqualTo(204);
        assertThat(student.browser().get(video).statusCode()).isEqualTo(200);

        // A suspension closes it until lifted.
        assertThat(admin.browser().post("/api/admin/courses/" + course + "/suspend",
                "{\"internalReport\":\"r\",\"ownerMessage\":\"m\"}").statusCode()).isEqualTo(204);
        assertThat(student.browser().get(video).statusCode()).isEqualTo(404);
        assertThat(student.browser().get("/api/learn").body()).doesNotContain(course);
        assertThat(admin.browser().post("/api/admin/suspensions/" + course + "/lift", "{}").statusCode())
                .isEqualTo(204);

        var match = Pattern.compile("\\{\"id\":\"([^\"]+)\",\"courseId\":\"" + course)
                .matcher(admin.browser().get("/api/admin/access").body());
        assertThat(match.find()).isTrue();
        assertThat(admin.browser().delete("/api/admin/access/" + match.group(1)).statusCode()).isEqualTo(204);
        assertThat(student.browser().get(video).statusCode()).isEqualTo(404);
    }

    private User signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = "0936%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return new User(browser, phone);
    }
}
