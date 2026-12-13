package ir.msi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import ir.msi.education.application.CourseTrashService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "msi.course-trash.purge-cron=-")
class CourseTrashFlowTest {

    private static final String COURSE = """
            {"title":"Trash lifecycle test","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"Course description"}
            """;

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    CourseTrashService trash;

    @Test
    void staffDeleteNotifiesOwnerAndRestoresForChangesWhenAllowed() throws Exception {
        TestBrowser owner = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = createSubmittedCourse(owner);

        assertThat(admin.delete("/api/admin/courses/" + id,
                deletion("staff-only report", "Please revise the course before resubmitting.", true))
                .statusCode()).isEqualTo(204);

        var trash = admin.get("/api/admin/trash/courses");
        assertThat(trash.statusCode()).isEqualTo(200);
        assertThat(trash.body()).contains(id, "staff-only report", "Please revise the course before resubmitting.");

        var notices = owner.get("/api/my-courses/deletion-notices");
        assertThat(notices.statusCode()).isEqualTo(200);
        assertThat(notices.body()).contains("Please revise the course before resubmitting.");
        assertThat(notices.body()).doesNotContain("staff-only report");
        // Staff removals are owner notices, not entries in the owner's personal trash.
        assertThat(owner.get("/api/my-courses/trash").body()).doesNotContain(id);
        assertThat(owner.get("/api/my-courses/" + id).statusCode()).isEqualTo(404);

        assertThat(admin.post("/api/admin/trash/courses/" + id + "/restore", "{}").statusCode()).isEqualTo(204);
        var restored = owner.get("/api/my-courses/" + id);
        assertThat(restored.statusCode()).isEqualTo(200);
        assertThat(restored.body()).contains("NEEDS_CHANGES");
        assertThat(restored.body()).contains("Please revise the course before resubmitting.");

        assertThat(owner.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(204);
        assertThat(owner.post("/api/my-courses/" + id + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/my-courses/" + id).body()).contains("PENDING");
    }

    @Test
    void ownerCanTrashRestoreAndPermanentlyDeleteTheirPublishedCourse() throws Exception {
        // The same account has the platform OWNER role and owns this course.
        TestBrowser owner = signedIn("OWNER");
        TestBrowser anotherOwner = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = createSubmittedCourse(owner);

        jdbc.update("UPDATE marketplace.course_listing SET status = 'PUBLISHED' WHERE course_id = ?::uuid", id);
        assertThat(owner.get("/api/catalog/" + id).statusCode()).isEqualTo(200);

        // Even a platform OWNER must use the personal path for a course they own.
        assertThat(owner.delete("/api/admin/courses/" + id,
                deletion("self-moderation attempt", "Self-owned course", true)).statusCode()).isEqualTo(403);

        // A course owner can remove a published course, not just drafts or pending courses.
        assertThat(owner.delete("/api/courses/" + id).statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/catalog/" + id).statusCode()).isEqualTo(404);
        assertThat(owner.get("/api/my-courses/trash").body()).contains(id);
        assertThat(owner.get("/api/my-courses/trash").body()).doesNotContain("internalReport");
        assertThat(owner.get("/api/my-courses/deletion-notices").body()).doesNotContain(id);
        // Owner-initiated deletions belong exclusively to personal trash, not the staff trash.
        assertThat(admin.get("/api/admin/trash/courses").body()).doesNotContain(id);
        assertThat(admin.post("/api/admin/trash/courses/" + id + "/restore", "{}").statusCode()).isEqualTo(404);
        assertThat(owner.delete("/api/admin/trash/courses/" + id).statusCode()).isEqualTo(404);

        // Personal trash and its actions are scoped to both the course owner and the deleting owner.
        assertThat(anotherOwner.get("/api/my-courses/trash").body()).doesNotContain(id);
        assertThat(anotherOwner.post("/api/my-courses/trash/" + id + "/restore", "{}").statusCode())
                .isEqualTo(404);
        assertThat(anotherOwner.delete("/api/my-courses/trash/" + id).statusCode()).isEqualTo(404);

        // Owner restoration preserves publication instead of converting the course into a new review.
        assertThat(owner.post("/api/my-courses/trash/" + id + "/restore", "{}").statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/my-courses/" + id).body()).contains("PUBLISHED");
        assertThat(owner.get("/api/catalog/" + id).statusCode()).isEqualTo(200);
        assertThat(owner.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(409);

        // The same owner may permanently remove the course from the personal trash.
        assertThat(owner.delete("/api/courses/" + id).statusCode()).isEqualTo(204);
        assertThat(owner.delete("/api/my-courses/trash/" + id).statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/my-courses/trash").body()).doesNotContain(id);
        assertCourseDataRemoved(id);
    }

    @Test
    void restoreWithoutEditPermissionKeepsCourseLockedAndRejected() throws Exception {
        TestBrowser owner = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = createCourse(owner);

        assertThat(admin.delete("/api/admin/courses/" + id,
                deletion("compliance report", "This course cannot be edited or resubmitted.", false))
                .statusCode()).isEqualTo(204);
        assertThat(admin.post("/api/admin/trash/courses/" + id + "/restore", "{}").statusCode()).isEqualTo(204);

        var restored = owner.get("/api/my-courses/" + id);
        assertThat(restored.statusCode()).isEqualTo(200);
        assertThat(restored.body()).contains("REJECTED");
        assertThat(owner.put("/api/courses/" + id, COURSE).statusCode()).isEqualTo(409);
    }

    @Test
    void onlyOwnerCanPermanentlyDeleteAndExpiredCoursesCannotBeRestored() throws Exception {
        TestBrowser owner = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser siteOwner = signedIn("OWNER");
        String id = createSubmittedCourse(owner);
        jdbc.update("""
                INSERT INTO marketplace.course_correction
                    (id, course_id, reviewer_id, field, old_value, new_value, created_at)
                VALUES (?::uuid, ?::uuid, ?::uuid, 'title', 'Old title', 'New title', now())
                """, UUID.randomUUID().toString(), id, UUID.randomUUID().toString());

        assertThat(admin.delete("/api/admin/courses/" + id,
                deletion("report", "Owner notice", true)).statusCode()).isEqualTo(204);
        assertThat(admin.delete("/api/admin/trash/courses/" + id).statusCode()).isEqualTo(403);
        assertThat(siteOwner.delete("/api/admin/trash/courses/" + id).statusCode()).isEqualTo(204);
        assertThat(admin.get("/api/admin/trash/courses").body()).doesNotContain(id);
        assertCourseDataRemoved(id);

        String expiredId = createSubmittedCourse(owner);
        assertThat(admin.delete("/api/admin/courses/" + expiredId,
                deletion("report", "Owner notice", true)).statusCode()).isEqualTo(204);
        jdbc.update("UPDATE education.course SET deleted_at = now() - interval '31 days' WHERE id = ?::uuid",
                expiredId);
        assertThat(admin.post("/api/admin/trash/courses/" + expiredId + "/restore", "{}").statusCode())
                .isEqualTo(410);
        assertThat(trash.purgeExpired()).isEqualTo(1);
        assertCourseDataRemoved(expiredId);
    }

    private void assertCourseDataRemoved(String courseId) {
        assertThat(count("SELECT count(*) FROM education.course WHERE id = ?::uuid", courseId)).isZero();
        assertThat(count("SELECT count(*) FROM education.lesson WHERE course_id = ?::uuid", courseId)).isZero();
        assertThat(count("SELECT count(*) FROM education.chapter WHERE course_id = ?::uuid", courseId)).isZero();
        assertThat(count("SELECT count(*) FROM education.course_topic WHERE course_id = ?::uuid", courseId)).isZero();
        assertThat(count("SELECT count(*) FROM marketplace.course_listing WHERE course_id = ?::uuid", courseId)).isZero();
        assertThat(count("SELECT count(*) FROM marketplace.course_correction WHERE course_id = ?::uuid", courseId)).isZero();
    }

    private int count(String sql, String courseId) {
        return jdbc.queryForObject(sql, Integer.class, courseId);
    }

    private String createSubmittedCourse(TestBrowser browser) throws Exception {
        String id = createCourse(browser);
        browser.addCover(id);
        browser.addLesson(id);
        assertThat(browser.post("/api/my-courses/" + id + "/submit", "{}").statusCode()).isEqualTo(204);
        return id;
    }

    private String createCourse(TestBrowser browser) throws Exception {
        var response = browser.post("/api/courses", COURSE);
        assertThat(response.statusCode()).isEqualTo(201);
        String body = response.body();
        int start = body.indexOf(':') + 2;
        int end = body.indexOf('"', start);
        return body.substring(start, end);
    }

    private TestBrowser signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String phone = "0936%07d".formatted(digits);
        String json = """
                {"phone":"%s","password":"a-good-password"}
                """.formatted(phone);
        assertThat(browser.post("/api/auth/register", json).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", json).statusCode()).isEqualTo(204);
        return browser;
    }

    private static String deletion(String report, String message, boolean allowEdit) {
        return """
                {"internalReport":"%s","ownerMessage":"%s","allowOwnerEditAfterRestore":%s}
                """.formatted(report, message, allowEdit);
    }
}
