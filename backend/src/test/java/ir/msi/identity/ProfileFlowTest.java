package ir.msi.identity;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.concurrent.ThreadLocalRandom;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProfileFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    JdbcTemplate jdbc;

    private final String username = "u" + ThreadLocalRandom.current().nextInt(100_000_000);

    @Test
    void createEditAndShowPublicly() throws Exception {
        TestBrowser owner = signedIn();
        assertThat(owner.get("/api/profile").statusCode()).isEqualTo(404);

        assertThat(owner.put("/api/profile", profile(username.toUpperCase(), "Sara", "first")).statusCode())
                .isEqualTo(204);
        assertThat(owner.put("/api/profile", profile(username, "Sara N", "second")).statusCode()).isEqualTo(204);
        assertThat(owner.put("/api/profile", profile(username + "x", "Sara N", "")).statusCode()).isEqualTo(422);

        var visitor = new TestBrowser(port).get("/api/profiles/" + username);
        assertThat(visitor.statusCode()).isEqualTo(200);
        assertThat(visitor.body()).contains("Sara N", "second").doesNotContain("+98", "phone", "accountId");
    }

    @Test
    void usernameIsUniqueAndReservedNamesAreRefused() throws Exception {
        assertThat(signedIn().put("/api/profile", profile(username, "First", "")).statusCode()).isEqualTo(204);

        TestBrowser second = signedIn();
        assertThat(second.put("/api/profile", profile(username, "Second", "")).statusCode()).isEqualTo(409);
        assertThat(second.put("/api/profile", profile("admin", "Second", "")).statusCode()).isEqualTo(400);
        assertThat(second.put("/api/profile", profile("ab", "Second", "")).statusCode()).isEqualTo(400);
        assertThat(second.put("/api/profile", profile(username + "y", " ", "")).statusCode()).isEqualTo(400);
    }

    @Test
    void anonymousVisitorsCanOnlyReadPublicProfiles() throws Exception {
        TestBrowser visitor = new TestBrowser(port);
        assertThat(visitor.get("/api/profile").statusCode()).isEqualTo(401);
        assertThat(visitor.put("/api/profile", profile(username, "Nobody", "")).statusCode()).isEqualTo(401);
        assertThat(visitor.get("/api/profiles/" + username).statusCode()).isEqualTo(404);
    }

    @Test
    void detailsAndLinksAreCheckedAndAgeIsShownOnlyWhenChosen() throws Exception {
        TestBrowser owner = signedIn();
        String who = "\"username\":\"%s\",\"displayName\":\"Sara\",\"bio\":\"hi\"".formatted(username);
        String links = "{\"INSTAGRAM\":\"https://www.instagram.com/sara\",\"TELEGRAM\":\"t.me/sara\","
                + "\"WEBSITE\":\"https://sara.example.ir\"}";
        assertThat(owner.put("/api/profile", "{" + who + ",\"activity\":\"Mixing engineer\",\"birthYear\":1370,"
                + "\"links\":" + links + "}").statusCode()).isEqualTo(204);

        // Age is off until its owner turns it on; the owner always sees their own.
        var visitor = new TestBrowser(port);
        assertThat(visitor.get("/api/profiles/" + username).body())
                .contains("Mixing engineer", "https://www.instagram.com/sara", "https://t.me/sara",
                        "https://sara.example.ir", "\"birthYear\":null", "\"showAge\":false", "\"followers\":0")
                .doesNotContain("1370");
        assertThat(owner.get("/api/profile").body()).contains("\"birthYear\":1370");
        assertThat(owner.put("/api/profile", "{" + who + ",\"birthYear\":1370,\"showAge\":true}").statusCode())
                .isEqualTo(204);
        assertThat(visitor.get("/api/profiles/" + username).body()).contains("\"birthYear\":1370", "https://t.me/sara");

        // Leaving the optional parts out keeps them; a blank address removes one link.
        assertThat(owner.put("/api/profile", "{" + who + "}").statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/profile").body()).contains("Mixing engineer", "https://t.me/sara");
        assertThat(owner.put("/api/profile", "{" + who + ",\"links\":{\"TELEGRAM\":\"\"}}").statusCode()).isEqualTo(204);
        assertThat(owner.get("/api/profile").body()).doesNotContain("t.me").doesNotContain("instagram");

        // Wrong network, plain http, a script, a password in the address, a made-up kind or a silly year.
        for (String bad : new String[] {"{\"INSTAGRAM\":\"https://evil.example/sara\"}", "{\"INSTAGRAM\":\"http://instagram.com/s\"}",
                "{\"WEBSITE\":\"javascript:alert(1)\"}", "{\"WEBSITE\":\"https://user:pw@sara.example.ir\"}",
                "{\"MYSPACE\":\"https://myspace.com/s\"}", "{\"YOUTUBE\":\"https://youtube.com.evil.example/s\"}"}) {
            assertThat(owner.put("/api/profile", "{" + who + ",\"links\":" + bad + "}").statusCode())
                    .as(bad).isEqualTo(400);
        }
        assertThat(owner.put("/api/profile", "{" + who + ",\"birthYear\":1800}").statusCode()).isEqualTo(400);
    }

    @Test
    void picturesAreCroppedShrunkAndServedToEveryone() throws Exception {
        TestBrowser owner = signedIn();
        assertThat(owner.putFile("/api/profile/avatar", "image/png", TestBrowser.png(600, 400)).statusCode())
                .as("a username comes first").isEqualTo(409);
        assertThat(owner.put("/api/profile", profile(username, "Sara", "")).statusCode()).isEqualTo(204);
        assertThat(new TestBrowser(port).get("/api/profiles/" + username + "/avatar").statusCode()).isEqualTo(404);

        assertThat(owner.putFile("/api/profile/avatar", "image/png", TestBrowser.png(1000, 600)).statusCode()).isEqualTo(204);
        assertThat(owner.putFile("/api/profile/header", "image/png", TestBrowser.png(2400, 1200)).statusCode()).isEqualTo(204);
        var visitor = new TestBrowser(port);
        var avatar = visitor.download("/api/profiles/" + username + "/avatar", null);
        var header = visitor.download("/api/profiles/" + username + "/header", null);
        assertThat(avatar.statusCode()).isEqualTo(200);
        assertThat(avatar.body().length).isLessThanOrEqualTo(600 * 1024);
        BufferedImage square = ImageIO.read(new ByteArrayInputStream(avatar.body()));
        assertThat(square.getWidth()).isEqualTo(512);
        assertThat(square.getHeight()).isEqualTo(512);
        BufferedImage wide = ImageIO.read(new ByteArrayInputStream(header.body()));
        assertThat(wide.getWidth()).isEqualTo(1600);
        assertThat(wide.getHeight()).isEqualTo(400);
        assertThat(visitor.get("/api/profiles/" + username).body()).contains("\"hasAvatar\":true", "\"hasHeader\":true");

        // Too small, not an image at all, and signed out.
        assertThat(owner.putFile("/api/profile/avatar", "image/png", TestBrowser.png(50, 50)).statusCode()).isEqualTo(422);
        assertThat(owner.putFile("/api/profile/avatar", "image/png", "not a picture".getBytes()).statusCode()).isEqualTo(415);
        assertThat(visitor.putFile("/api/profile/avatar", "image/png", TestBrowser.png(600, 600)).statusCode()).isIn(401, 403);

        assertThat(owner.delete("/api/profile/avatar").statusCode()).isEqualTo(204);
        assertThat(visitor.get("/api/profiles/" + username + "/avatar").statusCode()).isEqualTo(404);
        assertThat(visitor.get("/api/profiles/" + username + "/header").statusCode()).isEqualTo(200);
    }

    @Test
    void staffCanEmptyAProfileThatBreaksTheRules() throws Exception {
        TestBrowser owner = signedIn();
        assertThat(owner.put("/api/profile", "{\"username\":\"%s\",\"displayName\":\"Sara\",\"bio\":\"rude\",\"activity\":\"x\"}"
                .formatted(username)).statusCode()).isEqualTo(204);
        assertThat(owner.putFile("/api/profile/avatar", "image/png", TestBrowser.png(600, 600)).statusCode()).isEqualTo(204);
        assertThat(owner.post("/api/admin/profiles/" + username + "/clear", "").statusCode()).isEqualTo(403);

        TestBrowser staff = signedIn("ADMIN");
        assertThat(staff.post("/api/admin/profiles/" + username + "/clear", "").statusCode()).isEqualTo(204);
        var after = new TestBrowser(port).get("/api/profiles/" + username).body();
        assertThat(after).contains("\"hasAvatar\":false").doesNotContain("rude");
        assertThat(new TestBrowser(port).get("/api/profiles/" + username + "/avatar").statusCode()).isEqualTo(404);
        assertThat(staff.post("/api/admin/profiles/nobodyhere/clear", "").statusCode()).isEqualTo(404);
    }

    @Test
    void followingIsIdempotentPublicAsACountAndNeverOfYourself() throws Exception {
        TestBrowser teacher = signedIn();
        assertThat(teacher.put("/api/profile", profile(username, "Sara", "")).statusCode()).isEqualTo(204);
        TestBrowser fan = signedIn();
        String follow = "/api/profiles/" + username + "/follow";

        assertThat(fan.get(follow).body()).contains("\"following\":false");
        assertThat(fan.put(follow, "").statusCode()).isEqualTo(204);
        assertThat(fan.put(follow, "").statusCode()).as("twice is once").isEqualTo(204);
        assertThat(fan.get(follow).body()).contains("\"following\":true");
        assertThat(new TestBrowser(port).get("/api/profiles/" + username).body()).contains("\"followers\":1");
        assertThat(teacher.put(follow, "").statusCode()).isEqualTo(422);
        assertThat(new TestBrowser(port).put(follow, "").statusCode()).isIn(401, 403);
        assertThat(fan.put("/api/profiles/nobodyhere/follow", "").statusCode()).isEqualTo(404);

        assertThat(fan.delete(follow).statusCode()).isEqualTo(204);
        assertThat(new TestBrowser(port).get("/api/profiles/" + username).body()).contains("\"followers\":0");
    }

    private TestBrowser signedIn() throws Exception {
        return signedIn(null);
    }

    private TestBrowser signedIn(String staffRole) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int phoneNumber = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0935%07d\",\"password\":\"a-good-password\"}"
                .formatted(phoneNumber);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (staffRole != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?", staffRole,
                    "+98" + "935%07d".formatted(phoneNumber));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }

    private static String profile(String username, String displayName, String bio) {
        return "{\"username\":\"%s\",\"displayName\":\"%s\",\"bio\":\"%s\"}".formatted(username, displayName, bio);
    }
}
