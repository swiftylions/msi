package ir.msi.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CatalogFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    private final String marker = "t" + ThreadLocalRandom.current().nextInt(100_000_000);

    @Test
    void onlyPublishedCoursesArePublicAndSearchable() throws Exception {
        TestBrowser teacher = signedIn(null);
        teacher.put("/api/profile",
                "{\"username\":\"%s\",\"displayName\":\"Teacher %s\",\"bio\":\"\"}".formatted(marker, marker));
        // Typed with an Arabic yeh, searched with a Persian one.
        String id = create(teacher, "\u0645\u064A\u06A9\u0633 " + marker);
        String draft = create(teacher, "draft " + marker);
        TestBrowser visitor = new TestBrowser(port);
        assertThat(visitor.get("/api/catalog/" + id).statusCode()).isEqualTo(404);

        teacher.addCover(id);
        teacher.addLesson(id);
        teacher.post("/api/my-courses/" + id + "/submit", "");
        assertThat(visitor.get("/api/catalog?q=" + marker).body()).doesNotContain(id);
        assertThat(signedIn("ADMIN").post("/api/admin/reviews/" + id + "/approve", "").statusCode()).isEqualTo(204);

        String query = URLEncoder.encode("\u0645\u06CC\u06A9\u0633 " + marker, StandardCharsets.UTF_8);
        assertThat(visitor.get("/api/catalog?q=" + query).body())
                .contains(id, "Teacher " + marker)
                .doesNotContain(draft, "owner", "reviewNote", "+98");
        assertThat(visitor.get("/api/catalog?q=" + marker + "&type=SHORT&level=BEGINNER").body()).contains(id);
        assertThat(visitor.get("/api/catalog?q=" + marker + "&level=ADVANCED").body()).doesNotContain(id);
        // Filters: one of several values matches, different filters must all match.
        String base = "/api/catalog?q=" + marker;
        String subcategory = URLEncoder.encode("مسترینگ", StandardCharsets.UTF_8);
        String group = URLEncoder.encode("میکس، مسترینگ و پردازش صوت", StandardCharsets.UTF_8);
        assertThat(visitor.get(base + "&tier=SILVER&tier=GOLD&duration=UNDER_1H&category=" + subcategory
                + "&group=" + group).body()).contains(id);
        assertThat(visitor.get(base + "&tier=DIAMOND").body()).doesNotContain(id);
        assertThat(visitor.get(base + "&duration=OVER_10H").body()).doesNotContain(id);
        assertThat(visitor.get(base + "&group=" + URLEncoder.encode("طراحی صدا و سنتز", StandardCharsets.UTF_8))
                .body()).doesNotContain(id);
        assertThat(visitor.get(base + "&category=nothing").statusCode()).isEqualTo(400);
        assertThat(visitor.get(base + "&duration=nothing").statusCode()).isEqualTo(400);
        for (String order : new String[] {"NEWEST", "OLDEST", "TITLE"}) {
            assertThat(visitor.get(base + "&sort=" + order).body()).contains(id);
        }
        assertThat(visitor.get(base + "&sort=nothing").statusCode()).isEqualTo(400);
        // Wildcards are searched literally.
        assertThat(visitor.get("/api/catalog?q=%25" + marker).body()).doesNotContain(id);
        assertThat(visitor.get("/api/catalog/" + id).statusCode()).isEqualTo(200);
        assertThat(visitor.get("/api/catalog/" + id + "/cover").statusCode()).isEqualTo(200);
        assertThat(visitor.get("/api/catalog/" + draft).statusCode()).isEqualTo(404);
        assertThat(visitor.get("/api/catalog?page=-1").statusCode()).isEqualTo(400);
    }

    private static String create(TestBrowser browser, String title) throws Exception {
        var response = browser.post("/api/courses", ("{\"title\":\"%s\",\"topics\":[\"مسترینگ\"],\"type\":\"SHORT\","
                + "\"level\":\"BEGINNER\",\"tier\":\"GOLD\",\"description\":\"text\"}").formatted(title));
        var matcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(response.body());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private TestBrowser signedIn(String staffRole) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0937%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (staffRole != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    staffRole, "+98937%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
