package ir.msi.education.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The teacher-to-channel map and the video settings (V23). */
@Repository
public class VideoTables {

    public record Channel(UUID accountId, String channelId, String title) {
    }

    private final JdbcClient jdbc;

    VideoTables(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<String> channelOf(UUID accountId) {
        return jdbc.sql("SELECT channel_id FROM education.video_channel WHERE account_id = :a")
                .param("a", accountId).query(String.class).optional();
    }

    /** False when another request saved a channel for this teacher first. */
    public boolean saveChannel(UUID accountId, String channelId, String title) {
        return jdbc.sql("""
                INSERT INTO education.video_channel (account_id, channel_id, title) VALUES (:a, :c, :t)
                ON CONFLICT (account_id) DO NOTHING""")
                .param("a", accountId).param("c", channelId).param("t", title).update() == 1;
    }

    public List<Channel> channels() {
        return jdbc.sql("SELECT account_id, channel_id, title FROM education.video_channel ORDER BY created_at")
                .query((rs, n) -> new Channel(rs.getObject("account_id", UUID.class), rs.getString("channel_id"),
                        rs.getString("title")))
                .list();
    }

    public Optional<Channel> channel(UUID accountId) {
        return jdbc.sql("SELECT account_id, channel_id, title FROM education.video_channel WHERE account_id = :a")
                .param("a", accountId)
                .query((rs, n) -> new Channel(rs.getObject("account_id", UUID.class), rs.getString("channel_id"),
                        rs.getString("title")))
                .optional();
    }

    public void saveChannelTitle(UUID accountId, String title) {
        jdbc.sql("UPDATE education.video_channel SET title = :t WHERE account_id = :a")
                .param("a", accountId).param("t", title).update();
    }

    public Optional<String> setting(String name) {
        return jdbc.sql("SELECT value FROM education.video_setting WHERE name = :n")
                .param("n", name).query(String.class).optional();
    }

    /** Whether video links only play for the IP address that asked for them. */
    public boolean ipLock() {
        return setting("ip_lock").map(Boolean::parseBoolean).orElse(false);
    }

    public void saveSetting(String name, String value) {
        jdbc.sql("""
                INSERT INTO education.video_setting (name, value) VALUES (:n, :v)
                ON CONFLICT (name) DO UPDATE SET value = :v, changed_at = now()""")
                .param("n", name).param("v", value).update();
    }
}
