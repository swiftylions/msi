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
class PlaylistFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void listsArePrivateUntilTheirOwnerShowsThem() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser teacher = signedIn(null);
        TestBrowser fan = signedIn(null);
        TestBrowser visitor = new TestBrowser(port);
        String marker = "p" + ThreadLocalRandom.current().nextInt(100_000_000);
        String teacherName = marker + "t";
        String fanName = marker + "f";
        assertThat(teacher.put("/api/profile", profile(teacherName, "Full Name", "Stage")).statusCode()).isEqualTo(204);
        assertThat(visitor.get("/api/profiles/" + teacherName).body()).contains("Full Name", "Stage");

        var created = teacher.post("/api/courses", """
                {"title":"Listed","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        String favorite = "/api/my-playlists/favorites/courses/" + course;
        assertThat(fan.put(favorite, "").statusCode()).isEqualTo(404);

        teacher.addCover(course);
        teacher.addLesson(course);
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(admin.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);

        // Uploaded courses show on the profile until the owner hides the list.
        String teacherLists = "/api/profiles/" + teacherName + "/playlists";
        assertThat(visitor.get(teacherLists).body()).contains("UPLOADED", course);
        assertThat(teacher.put("/api/my-playlists/visibility/UPLOADED", "{\"visibility\":\"PRIVATE\"}").statusCode())
                .isEqualTo(204);
        assertThat(visitor.get(teacherLists).body()).doesNotContain(course);

        assertThat(fan.put("/api/profile", profile(fanName, "Fan", "")).statusCode()).isEqualTo(204);
        assertThat(fan.put(favorite, "").statusCode()).isEqualTo(204);
        assertThat(fan.put(favorite, "").statusCode()).isEqualTo(204);
        String fanLists = "/api/profiles/" + fanName + "/playlists";
        assertThat(visitor.get(fanLists).body()).doesNotContain(course);
        assertThat(fan.put("/api/my-playlists/visibility/FAVORITES", "{\"visibility\":\"PUBLIC\"}").statusCode())
                .isEqualTo(204);
        assertThat(visitor.get(fanLists).body()).contains("FAVORITES", course);

        var made = fan.post("/api/my-playlists", "{\"title\":\"Mine\",\"visibility\":\"PRIVATE\"}");
        assertThat(made.statusCode()).isEqualTo(201);
        var match = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(made.body());
        assertThat(match.find()).isTrue();
        String list = match.group(1);
        assertThat(fan.put("/api/my-playlists/" + list + "/courses/" + course, "").statusCode()).isEqualTo(204);
        assertThat(fan.get("/api/my-playlists/containing/" + course).body()).contains("\"favorite\":true", list);
        assertThat(fan.put("/api/my-playlists/" + list + "/order", "{\"courseIds\":[\"" + course + "\"]}")
                .statusCode()).isEqualTo(204);

        // Private to its owner, and nobody else can change it.
        assertThat(visitor.get("/api/playlists/" + list).statusCode()).isEqualTo(404);
        assertThat(teacher.get("/api/my-playlists/" + list).statusCode()).isEqualTo(404);
        assertThat(teacher.delete("/api/my-playlists/" + list).statusCode()).isEqualTo(404);
        assertThat(visitor.get("/api/my-playlists").statusCode()).isEqualTo(401);
        assertThat(fan.put("/api/my-playlists/" + list, "{\"title\":\"Mine\",\"visibility\":\"PUBLIC\"}")
                .statusCode()).isEqualTo(204);
        assertThat(visitor.get("/api/playlists/" + list).body()).contains("Mine", course, "Fan").doesNotContain("+98");

        // A list gives no access, and an archived course leaves the public view.
        assertThat(fan.get("/api/learn/" + course).statusCode()).isEqualTo(404);
        assertThat(teacher.post("/api/courses/" + course + "/archive", "").statusCode()).isEqualTo(204);
        assertThat(visitor.get("/api/playlists/" + list).body()).doesNotContain(course);

        assertThat(fan.delete("/api/my-playlists/" + list).statusCode()).isEqualTo(204);
    }

    private static String profile(String username, String name, String stageName) {
        return "{\"username\":\"%s\",\"displayName\":\"%s\",\"stageName\":\"%s\",\"bio\":\"\"}"
                .formatted(username, name, stageName);
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = "0936%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
