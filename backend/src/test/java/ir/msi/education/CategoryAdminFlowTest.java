package ir.msi.education;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CategoryAdminFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void ownerManagesCategoriesAndCoursesFollowRenames() throws Exception {
        TestBrowser owner = signedIn("OWNER");
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser teacher = signedIn(null);
        String tag = UUID.randomUUID().toString().substring(0, 8);

        // The seeded list from the migration is what visitors get.
        String seeded = new TestBrowser(port).get("/api/categories").body();
        assertThat(seeded).contains("مسترینگ", "تئوری موسیقی");

        // Only the owner edits; an admin or a teacher is refused.
        assertThat(admin.get("/api/admin/categories").statusCode()).isEqualTo(403);
        assertThat(admin.post("/api/admin/category-groups", "{\"name\":\"x" + tag + "\"}").statusCode()).isEqualTo(403);
        assertThat(teacher.get("/api/admin/categories").statusCode()).isEqualTo(403);

        var group = owner.post("/api/admin/category-groups", "{\"name\":\"گروه " + tag + "\"}");
        assertThat(group.statusCode()).isEqualTo(201);
        String groupId = id(group.body());
        assertThat(owner.post("/api/admin/category-groups", "{\"name\":\"گروه " + tag + "\"}").statusCode()).isEqualTo(409);
        assertThat(owner.post("/api/admin/category-groups", "{\"name\":\"  \"}").statusCode()).isEqualTo(400);

        var category = owner.post("/api/admin/category-groups/" + groupId + "/categories", "{\"name\":\"دسته " + tag + "\"}");
        assertThat(category.statusCode()).isEqualTo(201);
        String categoryId = id(category.body());
        // A category name is taken once across all groups, seeded ones included.
        assertThat(owner.post("/api/admin/category-groups/" + groupId + "/categories", "{\"name\":\"مسترینگ\"}").statusCode())
                .isEqualTo(409);
        assertThat(new TestBrowser(port).get("/api/categories").body()).contains("گروه " + tag, "دسته " + tag);

        // A teacher can tag a course with it.
        String created = teacher.post("/api/courses", """
                {"title":"Category flow","topics":["دسته %s"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """.formatted(tag)).body();
        assertThat(created).contains("id");
        assertThat(owner.get("/api/admin/categories").body()).contains("\"name\":\"دسته " + tag + "\",\"courses\":1");

        // A rename (a spelling fix) follows the course.
        assertThat(owner.put("/api/admin/categories/" + categoryId, "{\"name\":\"نام تازه " + tag + "\"}").statusCode())
                .isEqualTo(204);
        assertThat(jdbc.queryForObject("select count(*) from education.course_topic where name = ?", Integer.class,
                "نام تازه " + tag)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from education.course_topic where name = ?", Integer.class,
                "دسته " + tag)).isZero();

        // Moving to another group keeps the course tag.
        String other = id(owner.post("/api/admin/category-groups", "{\"name\":\"دوم " + tag + "\"}").body());
        assertThat(owner.put("/api/admin/categories/" + categoryId, "{\"groupId\":\"" + other + "\"}").statusCode())
                .isEqualTo(204);
        assertThat(jdbc.queryForObject("select count(*) from education.course_topic where name = ?", Integer.class,
                "نام تازه " + tag)).isEqualTo(1);

        // Deleting is allowed even though a course uses it: the course stays, it just loses that tag.
        assertThat(owner.delete("/api/admin/categories/" + categoryId).statusCode()).isEqualTo(204);
        assertThat(jdbc.queryForObject("select count(*) from education.course_topic where name = ?", Integer.class,
                "نام تازه " + tag)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from education.course where title = 'Category flow'",
                Integer.class)).isGreaterThanOrEqualTo(1);

        // Same for a whole group.
        String third = id(owner.post("/api/admin/category-groups/" + other + "/categories",
                "{\"name\":\"سوم " + tag + "\"}").body());
        assertThat(third).isNotBlank();
        assertThat(owner.delete("/api/admin/category-groups/" + groupId).statusCode()).isEqualTo(204);
        assertThat(owner.delete("/api/admin/category-groups/" + other).statusCode()).isEqualTo(204);
        assertThat(owner.delete("/api/admin/category-groups/" + other).statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).get("/api/categories").body()).doesNotContain(tag);

        // A course cannot be tagged with a name that is not a category.
        assertThat(teacher.post("/api/courses", """
                {"title":"Unknown","topics":["نام ناموجود %s"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """.formatted(tag)).statusCode()).isEqualTo(400);
    }

    private static String id(String json) {
        var match = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(json);
        assertThat(match.find()).isTrue();
        return match.group(1);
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
