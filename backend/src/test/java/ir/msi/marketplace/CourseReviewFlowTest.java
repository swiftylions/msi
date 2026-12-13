package ir.msi.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CourseReviewFlowTest {

    private static final String COURSE = """
            {"title":"Mixing basics","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"%s"}""";

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void draftIsReviewedRejectedFixedAndPublished() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = create(teacher, "");
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("\"DRAFT\"");
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(422);

        assertThat(teacher.put("/api/courses/" + id, COURSE.formatted("first")).statusCode()).isEqualTo(204);
        // Still refused: no lesson with a video yet.
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(422);
        teacher.addCover(id);
        teacher.addLesson(id);
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(204);
        // Locked while under review.
        assertThat(teacher.put("/api/courses/" + id, COURSE.formatted("sneaky")).statusCode()).isEqualTo(409);
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(409);
        assertThat(admin.get("/api/admin/reviews").body()).contains(id);

        assertThat(admin.post(decision(id, "request-changes"), "{\"note\":\"add detail\"}").statusCode())
                .isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("NEEDS_CHANGES", "add detail");
        assertThat(teacher.put("/api/courses/" + id, COURSE.formatted("second")).statusCode()).isEqualTo(204);
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(204);

        assertThat(admin.post(decision(id, "approve"), "").statusCode()).isEqualTo(204);
        assertThat(admin.post(decision(id, "approve"), "").statusCode()).isEqualTo(409);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("PUBLISHED");
        assertThat(teacher.put("/api/courses/" + id, COURSE.formatted("third")).statusCode()).isEqualTo(409);
    }

    @Test
    void peopleCannotTouchOthersCoursesOrReviewWithoutTheRole() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser stranger = signedIn(null);
        String id = create(teacher, "text");
        teacher.addCover(id);
        teacher.addLesson(id);

        assertThat(stranger.get("/api/my-courses/" + id).statusCode()).isEqualTo(404);
        assertThat(stranger.put("/api/courses/" + id, COURSE.formatted("x")).statusCode()).isEqualTo(404);
        assertThat(stranger.post(submit(id), "").statusCode()).isEqualTo(404);
        assertThat(stranger.get("/api/my-courses").body()).doesNotContain(id);

        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/admin/reviews").statusCode()).isEqualTo(403);
        assertThat(teacher.post(decision(id, "approve"), "").statusCode()).isEqualTo(403);
        assertThat(new TestBrowser(port).get("/api/admin/reviews").statusCode()).isEqualTo(401);
    }

    @Test
    void rejectionIsFinal() throws Exception {
        TestBrowser teacher = signedIn(null);
        String id = create(teacher, "text");
        teacher.addCover(id);
        teacher.addLesson(id);
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(204);

        assertThat(signedIn("ADMIN").post(decision(id, "reject"), "{\"note\":\"not ours\"}").statusCode())
                .isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("REJECTED", "not ours");
        assertThat(teacher.put("/api/courses/" + id, COURSE.formatted("again")).statusCode()).isEqualTo(409);
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(409);
    }

    @Test
    void adminsCannotReviewTheirOwnCourse() throws Exception {
        TestBrowser admin = signedIn("ADMIN");
        String id = create(admin, "text");
        admin.addCover(id);
        admin.addLesson(id);
        assertThat(admin.post(submit(id), "").statusCode()).isEqualTo(204);

        assertThat(admin.post(decision(id, "approve"), "").statusCode()).isEqualTo(403);
        assertThat(admin.post(decision(id, "request-changes"), "{\"note\":\"x\"}").statusCode()).isEqualTo(403);
        assertThat(admin.post(decision(id, "reject"), "{\"note\":\"x\"}").statusCode()).isEqualTo(403);
        assertThat(admin.get("/api/my-courses/" + id).body()).contains("PENDING");
    }

    @Test
    void theSiteOwnerPublishesTheirOwnCourse() throws Exception {
        TestBrowser owner = signedIn("OWNER");
        String id = create(owner, "text");
        owner.addCover(id);
        owner.addLesson(id);
        assertThat(owner.post(submit(id), "").statusCode()).isEqualTo(204);

        assertThat(owner.post(decision(id, "approve"), "").statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/my-courses/" + id).body()).contains("PUBLISHED");
    }

    @Test
    void tierIsRequiredToSubmit() throws Exception {
        TestBrowser teacher = signedIn(null);
        var response = teacher.post("/api/courses", COURSE.formatted("text").replace("\"tier\":\"GOLD\",", ""));
        var matcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(response.body());
        assertThat(matcher.find()).isTrue();
        teacher.addCover(matcher.group(1));
        teacher.addLesson(matcher.group(1));
        assertThat(teacher.post(submit(matcher.group(1)), "").statusCode()).isEqualTo(422);
    }

    @Test
    void reviewerCorrectsAndTheOwnerSeesWhatChangedAndWhy() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        String id = create(teacher, "typo text");
        teacher.addCover(id);
        teacher.addLesson(id);
        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(204);

        String corrected = "{\"course\":" + COURSE.formatted("fixed text");
        // A change without an explanation is refused and nothing is published.
        assertThat(admin.post(decision(id, "approve"), corrected + "}").statusCode()).isEqualTo(422);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("PENDING", "typo text");

        assertThat(admin.post(decision(id, "approve"), corrected + ",\"note\":\"spelling\"}").statusCode())
                .isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + id).body()).contains("PUBLISHED", "spelling",
                "\"field\":\"description\"", "\"before\":\"typo text\"", "\"after\":\"fixed text\"")
                .doesNotContain("\"field\":\"title\"");
    }

    @Test
    void courseGoalsAreTidiedLimitedAndPublished() throws Exception {
        TestBrowser teacher = signedIn(null);
        String id = create(teacher, "text");
        teacher.addCover(id);
        teacher.addLesson(id);
        String course = COURSE.formatted("text").strip();
        String open = course.substring(0, course.length() - 1);

        String goals = open + ",\"outcomes\":[\" mix a song \",\"\",\"master it\"],"
                + "\"requirements\":[\"a DAW\"],\"audience\":[\"new producers\"]}";
        assertThat(teacher.put("/api/courses/" + id, goals).statusCode()).isEqualTo(204);
        assertThat(teacher.get("/api/my-courses/" + id).body())
                .contains("\"outcomes\":[\"mix a song\",\"master it\"]", "a DAW", "new producers");

        String tooLong = open + ",\"outcomes\":[\"" + "x".repeat(201) + "\"]}";
        assertThat(teacher.put("/api/courses/" + id, tooLong).statusCode()).isEqualTo(400);

        assertThat(teacher.post(submit(id), "").statusCode()).isEqualTo(204);
        assertThat(signedIn("ADMIN").post(decision(id, "approve"), "").statusCode()).isEqualTo(204);
        assertThat(new TestBrowser(port).get("/api/catalog/" + id).body()).contains("mix a song", "new producers");
    }

    private static String submit(String id) {
        return "/api/my-courses/" + id + "/submit";
    }

    private static String decision(String id, String action) {
        return "/api/admin/reviews/" + id + "/" + action;
    }

    private static String create(TestBrowser browser, String description) throws Exception {
        var response = browser.post("/api/courses", COURSE.formatted(description));
        assertThat(response.statusCode()).isEqualTo(201);
        var matcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(response.body());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private TestBrowser signedIn(String staffRole) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0936%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (staffRole != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    staffRole, "+98936%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
