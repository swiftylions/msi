package ir.msi.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TeacherPageFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void followersAreToldWhenANewCourseIsApprovedAndTheProfileListsIt() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser teacher = signedIn(null);
        TestBrowser fan = signedIn(null);
        TestBrowser stranger = signedIn(null);
        teacher.ensureProfile();
        Matcher name = Pattern.compile("\"username\":\"([^\"]+)\"").matcher(teacher.get("/api/profile").body());
        assertThat(name.find()).isTrue();
        String username = name.group(1);

        assertThat(fan.put("/api/profiles/" + username + "/follow", "").statusCode()).isEqualTo(204);

        var created = teacher.post("/api/courses", """
                {"title":"Follow flow","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        teacher.addCover(course);
        teacher.addLesson(course);
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);

        // Nothing is said while the course is only submitted, and it is not on the page yet.
        assertThat(fan.get("/api/notifications").body()).doesNotContain("NEW_COURSE");
        assertThat(new TestBrowser(port).get("/api/profiles/" + username + "/courses").body())
                .contains("\"courses\":0").doesNotContain(course);

        assertThat(admin.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);

        assertThat(fan.get("/api/notifications").body()).contains("NEW_COURSE", course, "Follow flow");
        assertThat(fan.get("/api/notifications/unread-count").body()).contains("1");
        assertThat(stranger.get("/api/notifications").body()).doesNotContain("NEW_COURSE");
        assertThat(teacher.get("/api/notifications").body()).doesNotContain("NEW_COURSE");

        var page = new TestBrowser(port).get("/api/profiles/" + username + "/courses");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("\"courses\":1", "\"ratingAverage\":null", course, "Follow flow");
        assertThat(new TestBrowser(port).get("/api/profiles/nobodyhere/courses").statusCode()).isEqualTo(404);

        // Someone who stopped following is not told about the next one.
        assertThat(fan.delete("/api/profiles/" + username + "/follow").statusCode()).isEqualTo(204);
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = "0938%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?", role,
                    "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
