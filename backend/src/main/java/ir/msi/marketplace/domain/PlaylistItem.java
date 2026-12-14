package ir.msi.marketplace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "marketplace", name = "playlist_item")
public class PlaylistItem {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "playlist_id", nullable = false, updatable = false)
    private UUID playlistId;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Column(nullable = false)
    private int position;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    protected PlaylistItem() {
    }

    public PlaylistItem(UUID playlistId, UUID courseId, int position) {
        this.playlistId = playlistId;
        this.courseId = courseId;
        this.position = position;
        this.addedAt = Instant.now();
    }

    public void moveTo(int position) {
        this.position = position;
    }

    public UUID getPlaylistId() {
        return playlistId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public int getPosition() {
        return position;
    }
}
