package ir.msi.education;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import ir.msi.education.infrastructure.arvan.FakeArvanApi;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** Videos on the (pretend) ArvanCloud: the same access rules, a short-lived link instead of the bytes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"msi.video.storage=arvan-mock", "msi.video.link-lifetime=90m",
                "msi.storage.dir=target/test-storage-arvan"})
class ArvanStorageTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private FakeArvanApi arvan;

    @Test
    void uploadsGoToTheTeachersChannelAndWatchingGivesAShortLivedLink() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser stranger = signedIn(null);
        String course = create(teacher);
        teacher.addCover(course);
        String lesson = teacher.addLesson(course);
        String video = "/api/lessons/" + lesson + "/video";

        String key = jdbc.queryForObject("SELECT video_key FROM education.lesson WHERE id = ?::uuid",
                String.class, lesson);
        assertThat(key).startsWith("arvan:");
        assertThat(arvan.videos).containsKey(key.substring("arvan:".length()));
        // A second video from the same teacher goes to the same channel.
        int channelsBefore = arvan.channels.size();
        teacher.addLesson(course);
        assertThat(arvan.channels).hasSize(channelsBefore);

        var link = teacher.download(video, null);
        assertThat(link.statusCode()).isEqualTo(302);
        // The best of the three renditions, and never cached.
        assertThat(link.headers().firstValue("Location").orElse("")).startsWith("https://fake.arvanvod.invalid/")
                .contains("h_720");
        assertThat(link.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        long minutes = java.time.Duration.between(java.time.Instant.now(), arvan.lastExpiry).toMinutes();
        assertThat(minutes).isBetween(88L, 90L);

        // The player can ask for the links instead of being redirected, to offer every quality.
        // With an HLS playlist the first answer holds only that: no ready-made MP4 link to sniff.
        var info = teacher.get(video + "?as=json");
        assertThat(info.statusCode()).isEqualTo(200);
        assertThat(info.body()).contains("\"hls\":\"https://fake.arvanvod.invalid/", "master.m3u8", "\"mp4\":null")
                .doesNotContain(".mp4");
        // The MP4 files come only when the player asks for them (HLS did not play in this browser).
        var mp4 = teacher.get(video + "?as=mp4");
        assertThat(mp4.statusCode()).isEqualTo(200);
        assertThat(mp4.body()).contains("\"mp4\":\"https://fake.arvanvod.invalid/", "\"height\":240", "\"height\":720");
        assertThat(stranger.get(video + "?as=mp4").statusCode()).isEqualTo(404);
        assertThat(info.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(stranger.get(video + "?as=json").statusCode()).isEqualTo(404);

        // The access rules are the same as for files on our own disk.
        assertThat(stranger.download(video, null).statusCode()).isEqualTo(404);
        assertThat(admin.download(video, null).statusCode()).isEqualTo(404);
        assertThat(new TestBrowser(port).download(video, null).statusCode()).isEqualTo(401);

        String upload = "/api/courses/" + course + "/lessons/" + lesson;
        assertThat(teacher.delete(upload).statusCode()).isEqualTo(204);
        assertThat(arvan.videos).doesNotContainKey(key.substring("arvan:".length()));
    }

    @Test
    void onlyTheOwnerCanSwitchTheIpLockAndItReachesEveryChannelAndLink() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser owner = signedIn("OWNER");
        String course = create(teacher);
        teacher.addCover(course);
        String lesson = teacher.addLesson(course);
        String video = "/api/lessons/" + lesson + "/video";

        var start = owner.get("/api/admin/video-settings");
        assertThat(start.statusCode()).isEqualTo(200);
        assertThat(start.body()).contains("\"storage\":\"arvan-mock\"", "\"ipLock\":false", "\"linkMinutes\":90");

        assertThat(teacher.put("/api/admin/video-settings", "{\"ipLock\":true}").statusCode()).isEqualTo(403);
        assertThat(admin.put("/api/admin/video-settings", "{\"ipLock\":true}").statusCode()).isEqualTo(403);
        assertThat(owner.put("/api/admin/video-settings", "{}").statusCode()).isEqualTo(400);

        try {
            assertThat(owner.put("/api/admin/video-settings", "{\"ipLock\":true}").statusCode()).isEqualTo(204);
            assertThat(owner.get("/api/admin/video-settings").body()).contains("\"ipLock\":true");
            assertThat(arvan.channels.values()).isNotEmpty().allMatch(on -> on);
            assertThat(teacher.download(video, null).statusCode()).isEqualTo(302);
            assertThat(arvan.linkIps.getLast()).isNotBlank();

            // A teacher who starts after the switch gets a locked channel from the start.
            TestBrowser newcomer = signedIn(null);
            newcomer.addLesson(create(newcomer));
            assertThat(arvan.channels.values()).allMatch(on -> on);
        } finally {
            assertThat(owner.put("/api/admin/video-settings", "{\"ipLock\":false}").statusCode()).isEqualTo(204);
        }
        assertThat(arvan.channels.values()).allMatch(on -> !on);
        assertThat(teacher.download(video, null).statusCode()).isEqualTo(302);
        assertThat(arvan.linkIps.getLast()).isNull();
    }

    @Test
    void aChannelIsRenamedToItsOwnersUsernameOnTheNextUpload() throws Exception {
        TestBrowser teacher = signedIn(null);
        TestBrowser owner = signedIn("OWNER");
        String course = create(teacher);
        teacher.addLesson(course);
        String phone = teacher.get("/api/auth/me").body().replaceAll(".*\"phone\":\"([^\"]+)\".*", "$1");
        String id = jdbc.queryForObject("SELECT id::text FROM identity.user_account WHERE phone = ?", String.class, phone);
        assertThat(id).isNotNull();
        teacher.ensureProfile();
        String username = jdbc.queryForObject("SELECT username FROM identity.user_profile WHERE account_id = ?::uuid",
                String.class, id);
        teacher.addLesson(course);
        String channel = jdbc.queryForObject("SELECT channel_id FROM education.video_channel WHERE account_id = ?::uuid",
                String.class, id);
        assertThat(arvan.titles.get(channel)).isEqualTo("msi-" + username);
        assertThat(jdbc.queryForObject("SELECT title FROM education.video_channel WHERE account_id = ?::uuid",
                String.class, id)).isEqualTo("msi-" + username);
        assertThat(owner.post("/api/admin/video-settings/channel-names", "{}").statusCode()).isEqualTo(200);
    }

    private static String create(TestBrowser browser) throws Exception {
        var response = browser.post("/api/courses", "{\"title\":\"Hosted\",\"topics\":[\"مسترینگ\"],"
                + "\"type\":\"SHORT\",\"level\":\"BEGINNER\",\"tier\":\"GOLD\",\"description\":\"text\"}");
        assertThat(response.statusCode()).isEqualTo(201);
        return response.body().split("\"")[3];
    }

    private TestBrowser signedIn(String staffRole) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        int digits = ThreadLocalRandom.current().nextInt(10_000_000);
        String credentials = "{\"phone\":\"0938%07d\",\"password\":\"a-good-password\"}".formatted(digits);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (staffRole != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    staffRole, "+98938%07d".formatted(digits));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
