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
class SoftDeleteFlowTest {

    private static final String COURSE = """
            {"title":"Soft delete test","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","description":"draft"}
            """;

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void ownerAndStaffCanSoftDeleteCoursesAndDeletedCoursesDisappear() throws Exception {
        TestBrowser owner = signedIn("OWNER");
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");

        String ownerCourse = createCourse(owner);
        assertThat(owner.delete("/api/courses/" + ownerCourse).statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/my-courses/" + ownerCourse).statusCode()).isEqualTo(404);

        String teacherCourse = createCourse(teacher);
        assertThat(owner.delete("/api/courses/" + teacherCourse).statusCode()).isEqualTo(404);
        assertThat(admin.delete("/api/admin/courses/" + teacherCourse,
                deleteReason("گزارش داخلی", "پیام برای صاحب دوره", false)).statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + teacherCourse).statusCode()).isEqualTo(404);
    }

    @Test
    void adminCanRemoveOrdinaryAccountsAndDeletedSessionsAreRejected() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser target = signedIn(null);
        TestBrowser owner = signedIn("OWNER");

        String targetId = accountId(targetPhone);
        assertThat(admin.get("/api/admin/users").statusCode()).isEqualTo(200);
        assertThat(admin.delete("/api/admin/users/" + targetId).statusCode()).isEqualTo(204);
        assertThat(target.get("/api/auth/me").statusCode()).isEqualTo(401);
        assertThat(target.post("/api/auth/login", credentials(targetPhone)).statusCode()).isEqualTo(401);

        assertThat(admin.delete("/api/admin/users/" + accountId(adminPhone)).statusCode()).isEqualTo(409);
        assertThat(admin.delete("/api/admin/users/" + accountId(ownerPhone)).statusCode()).isEqualTo(403);
        assertThat(owner.get("/api/auth/me").statusCode()).isEqualTo(200);
    }

    @Test
    void adminCannotDeleteStaffButOwnerCan() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser owner = signedIn("OWNER");
        TestBrowser support = signedIn("SUPPORT");
        String supportId = accountId(supportPhone);

        assertThat(admin.delete("/api/admin/users/" + supportId).statusCode()).isEqualTo(403);
        assertThat(owner.delete("/api/admin/users/" + supportId).statusCode()).isEqualTo(204);
        assertThat(support.get("/api/auth/me").statusCode()).isEqualTo(401);
    }

    private String targetPhone;
    private String adminPhone;
    private String ownerPhone;
    private String supportPhone;

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String phone = "0936%07d".formatted(digits);
        if (role == null) targetPhone = phone;
        if ("ADMIN".equals(role)) adminPhone = phone;
        if ("OWNER".equals(role)) ownerPhone = phone;
        if ("SUPPORT".equals(role)) supportPhone = phone;

        String json = credentials(phone);
        assertThat(browser.post("/api/auth/register", json).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98936%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", json).statusCode()).isEqualTo(204);
        return browser;
    }

    private String createCourse(TestBrowser browser) throws Exception {
        var response = browser.post("/api/courses", COURSE);
        assertThat(response.statusCode()).isEqualTo(201);
        var matcher = Pattern.compile("\\"id\\":\\"([^\\"]+)\\"").matcher(response.body());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private static String deleteReason(String report, String message, boolean allowEdit) {
        return """
                {"internalReport":"%s","ownerMessage":"%s","allowOwnerEditAfterRestore":%s}
                """.formatted(report, message, allowEdit);
    }

    private String accountId(String phone) {
        return jdbc.queryForObject("SELECT id::text FROM identity.user_account WHERE phone = ?",
                String.class, "+98" + phone.substring(1));
    }

    private static String credentials(String phone) {
        return "{\\"phone\\":\\"%s\\",\\"password\\":\\"a-good-password\\"}".formatted(phone);
    }
}
