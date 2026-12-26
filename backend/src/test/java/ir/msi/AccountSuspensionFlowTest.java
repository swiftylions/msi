package ir.msi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccountSuspensionFlowTest {

    private static final String REASON = "{\"reason\":\"spam\"}";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    private record User(TestBrowser browser, String id, String credentials) {
    }

    @Test
    void suspensionHidesTheAccountAndItsCoursesUntilReactivated() throws Exception {
        User admin = signedIn("ADMIN");
        User teacher = signedIn(null);
        var created = teacher.browser().post("/api/courses", """
                {"title":"Hidden with owner","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        teacher.browser().addCover(course);
        teacher.browser().addLesson(course);
        assertThat(teacher.browser().post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(admin.browser().post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);
        var visitor = new TestBrowser(port);
        assertThat(visitor.get("/api/catalog/" + course).statusCode()).isEqualTo(200);

        String suspend = "/api/admin/users/" + teacher.id() + "/suspend";
        assertThat(admin.browser().post(suspend, "{\"reason\":\" \"}").statusCode()).isEqualTo(400);
        assertThat(admin.browser().post(suspend, REASON).statusCode()).isEqualTo(204);
        assertThat(teacher.browser().get("/api/auth/me").statusCode()).isEqualTo(401);
        assertThat(teacher.browser().post("/api/auth/login", teacher.credentials()).statusCode()).isEqualTo(401);
        assertThat(visitor.get("/api/catalog/" + course).statusCode()).isEqualTo(404);
        assertThat(visitor.get("/api/catalog?q=Hidden").body()).doesNotContain(course);

        String reactivate = "/api/admin/users/" + teacher.id() + "/reactivate";
        assertThat(admin.browser().post(reactivate, "{}").statusCode()).isEqualTo(204);
        assertThat(teacher.browser().post("/api/auth/login", teacher.credentials()).statusCode()).isEqualTo(204);
        assertThat(visitor.get("/api/catalog/" + course).statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM identity.account_event WHERE account_id = ?::uuid",
                Integer.class, teacher.id())).isEqualTo(2);
    }

    @Test
    void staffAccountsAreProtected() throws Exception {
        User admin = signedIn("ADMIN");
        User owner = signedIn("OWNER");
        User support = signedIn("SUPPORT");

        assertThat(admin.browser().post("/api/admin/users/" + admin.id() + "/suspend", REASON).statusCode())
                .isEqualTo(409);
        assertThat(admin.browser().post("/api/admin/users/" + owner.id() + "/suspend", REASON).statusCode())
                .isEqualTo(403);
        assertThat(admin.browser().post("/api/admin/users/" + support.id() + "/suspend", REASON).statusCode())
                .isEqualTo(403);
        assertThat(owner.browser().post("/api/admin/users/" + support.id() + "/suspend", REASON).statusCode())
                .isEqualTo(204);
        assertThat(support.browser().get("/api/auth/me").statusCode()).isEqualTo(401);
    }

    @Test
    void onlyTheOwnerChangesRolesAndItTakesEffectAtOnce() throws Exception {
        User admin = signedIn("ADMIN");
        User owner = signedIn("OWNER");
        User other = signedIn(null);
        String role = "/api/admin/users/" + other.id() + "/role";

        assertThat(admin.browser().put(role, "{\"role\":\"ADMIN\"}").statusCode()).isEqualTo(403);
        assertThat(owner.browser().put(role, "{\"role\":\"OWNER\"}").statusCode()).isEqualTo(422);
        assertThat(owner.browser().put("/api/admin/users/" + owner.id() + "/role", "{\"role\":\"ADMIN\"}")
                .statusCode()).isEqualTo(409);
        assertThat(other.browser().get("/api/admin/users").statusCode()).isEqualTo(403);

        assertThat(owner.browser().put(role, "{\"role\":\"ADMIN\"}").statusCode()).isEqualTo(204);
        assertThat(other.browser().get("/api/admin/users").statusCode()).isEqualTo(401);
        assertThat(other.browser().post("/api/auth/login", other.credentials()).statusCode()).isEqualTo(204);
        assertThat(other.browser().get("/api/admin/users").statusCode()).isEqualTo(200);
        var list = owner.browser().get("/api/admin/users").body();
        assertThat(list).contains(other.id()).contains("\"username\"");

        assertThat(owner.browser().put(role, "{\"role\":null}").statusCode()).isEqualTo(204);
        assertThat(other.browser().get("/api/admin/users").statusCode()).isEqualTo(401);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM identity.account_event WHERE account_id = ?::uuid",
                Integer.class, other.id())).isEqualTo(2);
    }

    private User signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0936%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        String phone = "+98936%07d".formatted(digits);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?", role, phone);
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        String id = jdbc.queryForObject("SELECT id::text FROM identity.user_account WHERE phone = ?",
                String.class, phone);
        return new User(browser, id, credentials);
    }
}
