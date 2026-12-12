package ir.msi.education.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "education", name = "lesson")
public class Lesson {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "course_id", nullable = false, updatable = false)
    private UUID courseId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false)
    private int position;

    @Column(name = "video_key", length = 200)
    private String videoKey;

    @Column(name = "video_name", length = 255)
    private String videoName;

    @Column(name = "video_bytes")
    private Long videoBytes;

    protected Lesson() {
    }

    public Lesson(UUID courseId, String title, int position) {
        this.courseId = courseId;
        this.title = title;
        this.position = position;
    }

    public void rename(String title) {
        this.title = title;
    }

    public void moveTo(int position) {
        this.position = position;
    }

    public void attachVideo(String key, String name, long bytes) {
        this.videoKey = key;
        this.videoName = name;
        this.videoBytes = bytes;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public String getTitle() {
        return title;
    }

    public int getPosition() {
        return position;
    }

    public String getVideoKey() {
        return videoKey;
    }

    public String getVideoName() {
        return videoName;
    }

    public Long getVideoBytes() {
        return videoBytes;
    }
}
