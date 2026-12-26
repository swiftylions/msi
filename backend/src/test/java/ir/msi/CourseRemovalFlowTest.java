package ir.msi;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.education.application.CourseLifecycleService;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** Trash for unpublished courses, archive for published ones, suspension by staff. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "msi.course-trash.purge-cron=-")
class CourseRemovalFlowTest {

    private static final String COURSE = """
            {"title":"Removal test","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"Course description"}
            """;
    private static final String SUSPEND = """
            {"internalReport":"staff-only report","ownerMessage":"Please fix the intro."}
            """;

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    CourseLifecycleService lifecycle;

    @Test
    void anUnpublishedCourseGoesToTheTrashAndComesBackAsItWas() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser stranger = signedIn(null);
        String id = submitted(teacher);

        assertThat(stranger.delete("/api/courses/" + id).statusCode()).isEqualTo(404);
        assertThat(teacher.delete("/api/courses/" + id).statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + id).statusCode()).isEqualTo(404);
        assertThat(teacher.get("/api/my-courses/trash").body()).contains(id);
        assertThat(stranger.get("/api/my-courses/trash").body()).doesNotContain(id);
        assertThat(stranger.post("/api/my-courses/trash/" + id + "/restore", "{}").statusCode()).isEqualTo(404);
        assertThat(stranger.delete("/api/my-courses/trash/" + id).statusCode()).isEqualTo(404);

        // A reviewer on a stale page cannot decide on a trashed course, not even the site owner.
        TestBrowser siteOwner = signedIn("OWNER");
        assertThat(siteOwner.get("/api/admin/reviews").body()).doesNotContain(id);
        assertThat(siteOwner.post("/api/admin/reviews/" + id + "/reject", "{\"note\":\"x\"}").statusCode())
                .isEqualTo(404);

        assertThat(teacher.post("/api/my-courses/trash/" + id + "/restore", "{}").statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("PENDING");
    }

    @Test
    void theTrashIsEmptiedByHandOrAfterThirtyDays() throws Exception {
        TestBrowser teacher = signedIn(null);
        String byHand = submitted(teacher);
        assertThat(teacher.delete("/api/courses/" + byHand).statusCode()).isEqualTo(204);
        assertThat(teacher.delete("/api/my-courses/trash/" + byHand).statusCode()).isEqualTo(204);
        assertDataRemoved(byHand);

        String expired = submitted(teacher);
        assertThat(teacher.delete("/api/courses/" + expired).statusCode()).isEqualTo(204);
        jdbc.update("UPDATE education.course SET deleted_at = now() - interval '31 days' WHERE id = ?::uuid", expired);
        assertThat(teacher.post("/api/my-courses/trash/" + expired + "/restore", "{}").statusCode()).isEqualTo(410);
        assertThat(lifecycle.purgeExpired()).isEqualTo(1);
        assertDataRemoved(expired);
        // The history outlives the course.
        assertThat(count("SELECT count(*) FROM education.course_event WHERE course_id = ?::uuid", expired))
                .isEqualTo(2);
    }

    @Test
    void aPublishedCourseIsArchivedNeverDeleted() throws Exception {
        TestBrowser teacher = signedIn(null);
        String id = published(teacher);

        assertThat(teacher.delete("/api/courses/" + id).statusCode()).isEqualTo(409);
        assertThat(teacher.post("/api/courses/" + id + "/archive", "").statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/catalog/" + id).statusCode()).isEqualTo(404);
        assertThat(teacher.get("/api/catalog?q=Removal").body()).doesNotContain(id);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("PUBLISHED", "\"archived\":true");

        assertThat(teacher.post("/api/courses/" + id + "/unarchive", "").statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/catalog/" + id).statusCode()).isEqualTo(200);
    }

    @Test
    void liftingASuspensionPutsThePublishedCourseStraightBack() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser siteOwner = signedIn("OWNER");
        String id = published(teacher);

        assertThat(teacher.post("/api/admin/courses/" + id + "/suspend", SUSPEND).statusCode()).isEqualTo(403);
        assertThat(admin.post("/api/admin/courses/" + id + "/suspend", SUSPEND).statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/catalog/" + id).statusCode()).isEqualTo(404);
        assertThat(admin.get("/api/admin/suspensions").body()).contains(id, "staff-only report");
        assertThat(teacher.get("/api/my-courses/" + id).body())
                .contains("Please fix the intro.", "PUBLISHED").doesNotContain("staff-only report");
        // The owner cannot slip out of a suspension.
        assertThat(teacher.delete("/api/courses/" + id).statusCode()).isEqualTo(409);
        assertThat(teacher.post("/api/courses/" + id + "/archive", "").statusCode()).isEqualTo(409);
        assertThat(teacher.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(409);
        // Only the site owner removes content for good.
        assertThat(admin.delete("/api/admin/suspensions/" + id).statusCode()).isEqualTo(403);

        assertThat(admin.post("/api/admin/suspensions/" + id + "/lift", "{}").statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/catalog/" + id).statusCode()).isEqualTo(200);
        assertThat(count("SELECT count(*) FROM education.course_event WHERE course_id = ?::uuid", id)).isEqualTo(2);
    }

    @Test
    void theSiteOwnerCanDeleteASuspendedPublishedCourse() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser siteOwner = signedIn("OWNER");
        String id = published(teacher);
        assertThat(admin.post("/api/admin/courses/" + id + "/suspend", SUSPEND).statusCode()).isEqualTo(204);

        assertThat(siteOwner.delete("/api/admin/suspensions/" + id).statusCode()).isEqualTo(204);
        assertDataRemoved(id);
    }

    @Test
    void staffCanChangeAPublishedCourseButItsTeacherCannot() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = published(teacher);

        assertThat(teacher.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(409);
        assertThat(admin.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(204);
        assertThat(admin.get("/api/admin/courses/" + id + "/state").body()).contains("PUBLISHED");
        assertThat(teacher.get("/api/admin/courses/" + id + "/state").statusCode()).isEqualTo(403);
        assertThat(signedIn(null).put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(404);
    }

    @Test
    void aSuspendedCourseCanBeSentBackForChanges() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = published(teacher);
        assertThat(admin.post("/api/admin/courses/" + id + "/suspend", SUSPEND).statusCode()).isEqualTo(204);

        assertThat(admin.post("/api/admin/suspensions/" + id + "/request-changes", "{\"note\":\"new intro\"}")
                .statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/catalog/" + id).statusCode()).isEqualTo(404);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("NEEDS_CHANGES", "new intro");
        assertThat(teacher.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(204);
        assertThat(teacher.post("/api/my-courses/" + id + "/submit", "").statusCode()).isEqualTo(204);
    }

    @Test
    void onlyTheSiteOwnerDeletesASuspendedUnpublishedCourse() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser siteOwner = signedIn("OWNER");
        String id = submitted(teacher);
        assertThat(admin.post("/api/admin/courses/" + id + "/suspend", SUSPEND).statusCode()).isEqualTo(204);
        // A suspended course leaves the review queue.
        assertThat(admin.get("/api/admin/reviews").body()).doesNotContain(id);

        assertThat(admin.delete("/api/admin/suspensions/" + id).statusCode()).isEqualTo(403);
        assertThat(siteOwner.delete("/api/admin/suspensions/" + id).statusCode()).isEqualTo(204);
        assertDataRemoved(id);
    }

    @Test
    void onlyTheSiteOwnerCanRemoveAnyCourseForGoodEvenAPublishedOne() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser siteOwner = signedIn("OWNER");
        String id = published(teacher);

        assertThat(teacher.delete("/api/admin/courses/" + id).statusCode()).isEqualTo(403);
        assertThat(admin.delete("/api/admin/courses/" + id).statusCode()).isEqualTo(403);
        assertThat(siteOwner.delete("/api/admin/courses/" + id).statusCode()).isEqualTo(204);
        assertDataRemoved(id);
        assertThat(teacher.get("/api/catalog/" + id).statusCode()).isEqualTo(404);
        assertThat(siteOwner.delete("/api/admin/courses/" + id).statusCode()).isEqualTo(404);
    }

    @Test
    void staffUseTheOwnerActionsForTheirOwnCourses() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        String id = submitted(admin);
        assertThat(admin.post("/api/admin/courses/" + id + "/suspend", SUSPEND).statusCode()).isEqualTo(403);
    }

    private void assertDataRemoved(String courseId) {
        for (String table : new String[] {"education.lesson", "education.chapter", "education.course_topic",
                "marketplace.course_listing", "marketplace.course_correction"}) {
            assertThat(count("SELECT count(*) FROM " + table + " WHERE course_id = ?::uuid", courseId)).isZero();
        }
        assertThat(count("SELECT count(*) FROM education.course WHERE id = ?::uuid", courseId)).isZero();
    }

    private int count(String sql, String courseId) {
        return jdbc.queryForObject(sql, Integer.class, courseId);
    }

    private String published(TestBrowser teacher) throws Exception {
        String id = submitted(teacher);
        assertThat(signedIn("ADMIN").post("/api/admin/reviews/" + id + "/approve", "").statusCode()).isEqualTo(204);
        return id;
    }

    private String submitted(TestBrowser browser) throws Exception {
        var response = browser.post("/api/courses", COURSE);
        assertThat(response.statusCode()).isEqualTo(201);
        String id = response.body().split("\"")[3];
        browser.addCover(id);
        browser.addLesson(id);
        assertThat(browser.post("/api/my-courses/" + id + "/submit", "{}").statusCode()).isEqualTo(204);
        return id;
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0936%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98936%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
