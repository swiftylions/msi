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
class RatingFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    private record User(TestBrowser browser, String phone) {
    }

    @Test
    void buyersRateOnceAndStaffCanRemove() throws Exception {
        User admin = signedIn("ADMIN");
        User teacher = signedIn(null);
        User buyer = signedIn(null);
        User second = signedIn(null);
        User stranger = signedIn(null);

        String course = publishedCourse(admin, teacher);
        String rate = "/api/my-ratings/" + course;
        String body = "{\"rating\":5,\"comment\":\"عالی بود\"}";

        // Only someone with access may rate; visitors are not even signed in.
        assertThat(stranger.browser().put(rate, body).statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).put(rate, body).statusCode()).isIn(401, 403);
        assertThat(stranger.browser().get(rate).body()).contains("\"canRate\":false");

        // The owner was told the course went live, and only they see it.
        assertThat(teacher.browser().get("/api/notifications").body()).containsOnlyOnce("COURSE_APPROVED");
        assertThat(stranger.browser().get("/api/notifications").body()).doesNotContain("COURSE_APPROVED");
        assertThat(teacher.browser().get("/api/notifications/unread-count").body()).contains("\"unread\":1");

        grant(admin, buyer, course);
        grant(admin, second, course);
        assertThat(buyer.browser().get(rate).body()).contains("\"canRate\":true", "\"rating\":null");
        assertThat(buyer.browser().put(rate, "{\"rating\":6}").statusCode()).isEqualTo(400);
        assertThat(buyer.browser().put(rate, "{\"rating\":0}").statusCode()).isEqualTo(400);
        assertThat(buyer.browser().put(rate, body).statusCode()).isEqualTo(204);
        // A first rating tells the owner; later edits do not.
        assertThat(teacher.browser().get("/api/notifications").body()).containsOnlyOnce("COURSE_RATED");
        assertThat(second.browser().put(rate, "{\"rating\":2}").statusCode()).isEqualTo(204);

        assertThat(second.browser().put(rate, "{\"rating\":3}").statusCode()).isEqualTo(204);
        String told = teacher.browser().get("/api/notifications").body();
        assertThat(told).contains("\"unread\":3");
        assertThat(stranger.browser().put("/api/notifications/00000000-0000-7000-8000-000000000000/read", "")
                .statusCode()).isEqualTo(404);
        assertThat(teacher.browser().put("/api/notifications/read", "").statusCode()).isEqualTo(204);
        assertThat(teacher.browser().get("/api/notifications/unread-count").body()).contains("\"unread\":0");

        // A second write replaces the first: still two ratings, average of 5 and 4 is 4.5.
        assertThat(second.browser().put(rate, "{\"rating\":4,\"comment\":\"  \"}").statusCode()).isEqualTo(204);
        String list = new TestBrowser(port).get("/api/catalog/" + course + "/ratings").body();
        assertThat(list).contains("\"average\":4.5", "\"count\":2", "عالی بود");
        assertThat(list).doesNotContain("phone");

        // The catalog shows it, and both rankings work. Granted access does not count as a student.
        String detail = new TestBrowser(port).get("/api/catalog/" + course).body();
        assertThat(detail).contains("\"ratingAverage\":4.5", "\"ratingCount\":2", "\"students\":0");
        assertThat(new TestBrowser(port).get("/api/catalog?sort=TOP_RATED").body()).contains(course);
        assertThat(new TestBrowser(port).get("/api/catalog?sort=POPULAR").body()).contains(course);

        // Hearts: counted per course, listed for the signed-in reader, and sortable.
        assertThat(buyer.browser().get("/api/my-playlists/favorites/ids").body()).doesNotContain(course);
        assertThat(buyer.browser().put("/api/my-playlists/favorites/courses/" + course, "").statusCode()).isEqualTo(204);
        assertThat(buyer.browser().get("/api/my-playlists/favorites/ids").body()).contains(course);
        assertThat(new TestBrowser(port).get("/api/catalog/" + course).body()).contains("\"favorites\":1");
        assertThat(new TestBrowser(port).get("/api/catalog?sort=MOST_LOVED").body()).contains(course);
        // A course with no price yet still shows, last, under both price orders.
        assertThat(new TestBrowser(port).get("/api/catalog?sort=PRICE_ASC").body()).contains(course);
        assertThat(new TestBrowser(port).get("/api/catalog?sort=PRICE_DESC").body()).contains(course);

        // Only staff remove another person's rating.
        var found = Pattern.compile("\\{\"id\":\"([^\"]+)\",\"courseId\":\"" + course + "\",\"courseTitle\":\"[^\"]*\",\"rating\":5")
                .matcher(admin.browser().get("/api/admin/ratings").body());
        assertThat(found.find()).isTrue();
        String ratingId = found.group(1);
        // Helpful votes: not on your own review, not as a visitor, one thumb per reader that can change or go.
        String vote = "/api/rating-votes/" + ratingId;
        assertThat(buyer.browser().put(vote, "{\"vote\":1}").statusCode()).isEqualTo(403);
        assertThat(new TestBrowser(port).put(vote, "{\"vote\":1}").statusCode()).isIn(401, 403);
        assertThat(second.browser().put(vote, "{\"vote\":2}").statusCode()).isEqualTo(400);
        assertThat(second.browser().put(vote, "{\"vote\":1}").statusCode()).isEqualTo(204);
        assertThat(second.browser().get("/api/catalog/" + course + "/ratings").body())
                .contains("\"likes\":1", "\"myVote\":1");
        assertThat(second.browser().put(vote, "{\"vote\":-1}").statusCode()).isEqualTo(204);
        assertThat(new TestBrowser(port).get("/api/catalog/" + course + "/ratings").body())
                .contains("\"likes\":0", "\"dislikes\":1", "\"myVote\":null");
        assertThat(second.browser().delete(vote).statusCode()).isEqualTo(204);
        assertThat(buyer.browser().get("/api/catalog/" + course + "/ratings").body()).contains("\"own\":true");

        assertThat(buyer.browser().get("/api/admin/ratings").statusCode()).isEqualTo(403);
        assertThat(buyer.browser().delete("/api/admin/ratings/" + ratingId).statusCode()).isEqualTo(403);
        assertThat(admin.browser().delete("/api/admin/ratings/" + ratingId, "{\"reason\":\"spam\"}").statusCode())
                .isEqualTo(204);

        String after = new TestBrowser(port).get("/api/catalog/" + course + "/ratings").body();
        assertThat(after).contains("\"average\":4.0", "\"count\":1").doesNotContain("عالی بود");
        assertThat(admin.browser().get("/api/admin/ratings").body()).contains("\"removeReason\":\"spam\"");
        // The author cannot post it again or erase the mark.
        assertThat(buyer.browser().put(rate, body).statusCode()).isEqualTo(403);
        assertThat(buyer.browser().delete(rate).statusCode()).isEqualTo(404);

        // Withdrawing your own rating.
        assertThat(second.browser().delete(rate).statusCode()).isEqualTo(204);
        assertThat(second.browser().delete(rate).statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).get("/api/catalog/" + course + "/ratings").body()).contains("\"count\":0");
    }

    private String publishedCourse(User admin, User teacher) throws Exception {
        var created = teacher.browser().post("/api/courses", """
                {"title":"Rating flow","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        teacher.browser().addCover(course);
        teacher.browser().addLesson(course);
        assertThat(teacher.browser().post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(admin.browser().post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);
        return course;
    }

    private void grant(User admin, User student, String course) throws Exception {
        String grant = "{\"phone\":\"%s\",\"courseId\":\"%s\"}".formatted(student.phone(), course);
        assertThat(admin.browser().post("/api/admin/access", grant).statusCode()).isEqualTo(204);
    }

    private User signedIn(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = "0937%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return new User(browser, phone);
    }
}
