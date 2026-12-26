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
class ReportFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void peopleReportAndStaffDecide() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser teacher = signedIn(null);
        TestBrowser reader = signedIn(null);
        teacher.ensureProfile();
        Matcher name = Pattern.compile("\"username\":\"([^\"]+)\"").matcher(teacher.get("/api/profile").body());
        assertThat(name.find()).isTrue();
        String username = name.group(1);

        String course = teacher.post("/api/courses", """
                {"title":"Report flow","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """).body().split("\"")[3];
        teacher.addCover(course);
        teacher.addLesson(course);
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(reader.post("/api/reports", report("COURSE", course, "SPAM", "")).statusCode())
                .as("not on the shelf yet").isEqualTo(404);
        assertThat(admin.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);

        assertThat(new TestBrowser(port).post("/api/reports", report("COURSE", course, "SPAM", "")).statusCode())
                .isIn(401, 403);
        assertThat(reader.post("/api/reports", report("COURSE", course, "COPYRIGHT", "copied")).statusCode()).isEqualTo(204);
        assertThat(reader.post("/api/reports", report("COURSE", course, "SPAM", "again")).statusCode())
                .as("twice is once").isEqualTo(204);
        assertThat(reader.post("/api/reports", report("PROFILE", username, "ABUSIVE", "")).statusCode()).isEqualTo(204);

        assertThat(teacher.post("/api/reports", report("PROFILE", username, "SPAM", "")).statusCode()).isEqualTo(422);
        assertThat(teacher.post("/api/reports", report("COURSE", course, "SPAM", "")).statusCode()).isEqualTo(422);
        assertThat(reader.post("/api/reports", report("PROFILE", "nobodyhere", "SPAM", "")).statusCode()).isEqualTo(404);
        assertThat(reader.post("/api/reports", report("COURSE", "not-an-id", "SPAM", "")).statusCode()).isEqualTo(404);
        assertThat(reader.post("/api/reports", report("RATING", course, "SPAM", "")).statusCode()).isEqualTo(404);
        assertThat(reader.post("/api/reports", "{\"kind\":\"COURSE\",\"target\":\"" + course + "\",\"reason\":\"BORED\"}")
                .statusCode()).isEqualTo(400);

        // Only staff read and decide them.
        assertThat(reader.get("/api/admin/reports").statusCode()).isEqualTo(403);
        var open = admin.get("/api/admin/reports?open=true").body();
        assertThat(open).contains("Report flow", "@" + username, "COPYRIGHT", "copied").doesNotContain("again");
        Matcher id = Pattern.compile("\"id\":\"([^\"]+)\",\"kind\":\"COURSE\"").matcher(open);
        assertThat(id.find()).isTrue();

        assertThat(reader.put("/api/admin/reports/" + id.group(1), "{\"status\":\"RESOLVED\"}").statusCode()).isEqualTo(403);
        assertThat(admin.put("/api/admin/reports/" + id.group(1), "{\"status\":\"OPEN\"}").statusCode()).isEqualTo(400);
        assertThat(admin.put("/api/admin/reports/" + id.group(1), "{\"status\":\"RESOLVED\"}").statusCode()).isEqualTo(204);
        assertThat(admin.get("/api/admin/reports?open=false").body()).contains("Report flow", "RESOLVED");
        assertThat(admin.get("/api/admin/reports?open=true").body()).doesNotContain("\"id\":\"" + id.group(1));
    }

    private static String report(String kind, String target, String reason, String note) {
        return "{\"kind\":\"%s\",\"target\":\"%s\",\"reason\":\"%s\",\"note\":\"%s\"}".formatted(kind, target, reason, note);
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = "0939%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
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
