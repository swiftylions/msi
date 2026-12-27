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
class CourseUrlFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    private static final String BODY = """
            {"title":"Url flow","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
            """;

    private String create(TestBrowser teacher) throws Exception {
        return teacher.post("/api/courses", BODY).body().split("\"")[3];
    }

    private int numberOf(String course) {
        return jdbc.queryForObject("SELECT number FROM education.course WHERE id = ?::uuid", Integer.class, course);
    }

    @Test
    void numbersCountUpFromOnePerTeacherAndAreNeverGivenTwice() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser other = signedIn(null);
        String one = create(teacher);
        String two = create(teacher);
        assertThat(numberOf(one)).isEqualTo(1);
        assertThat(numberOf(two)).isEqualTo(2);
        // Another teacher has a series of their own.
        assertThat(numberOf(create(other))).isEqualTo(1);

        assertThat(teacher.delete("/api/courses/" + two).statusCode()).isEqualTo(204);
        assertThat(teacher.delete("/api/my-courses/trash/" + two).statusCode()).isEqualTo(204);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM education.course WHERE id = ?::uuid", Integer.class, two))
                .isZero();
        // 2 is gone for good: the next course is 3, and the profile may show only 1 and 3.
        assertThat(numberOf(create(teacher))).isEqualTo(3);
    }

    @Test
    void theAddressLeadsToTheCourseOnlyOnceItIsPublished() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser teacher = signedIn(null);
        teacher.ensureProfile();
        Matcher name = Pattern.compile("\"username\":\"([^\"]+)\"").matcher(teacher.get("/api/profile").body());
        assertThat(name.find()).isTrue();
        String username = name.group(1);
        String course = create(teacher);
        int number = numberOf(course);
        TestBrowser visitor = new TestBrowser(port);
        String path = "/api/catalog/by/" + username + "/" + number;

        // A draft has no public address.
        assertThat(visitor.get(path).statusCode()).isEqualTo(404);
        teacher.addCover(course);
        teacher.addLesson(course);
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(visitor.get(path).statusCode()).isEqualTo(404);
        assertThat(admin.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);

        var found = visitor.get(path);
        assertThat(found.statusCode()).isEqualTo(200);
        assertThat(found.body()).contains(course);
        // The user name is not case sensitive; a wrong number or name is just "not found".
        assertThat(visitor.get("/api/catalog/by/" + username.toUpperCase() + "/" + number).statusCode()).isEqualTo(200);
        assertThat(visitor.get("/api/catalog/by/" + username + "/" + (number + 1)).statusCode()).isEqualTo(404);
        assertThat(visitor.get("/api/catalog/by/nobodyhere/" + number).statusCode()).isEqualTo(404);
        // Courses carry their number to the pages that link to them.
        assertThat(visitor.get("/api/catalog/" + course).body()).contains("\"number\":" + number);
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = "0936%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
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
