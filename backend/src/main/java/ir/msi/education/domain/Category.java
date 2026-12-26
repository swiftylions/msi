package ir.msi.education.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** A subject a course can be tagged with. Courses hold the name, so names are unique across all groups. */
@Entity
@Table(schema = "education", name = "category")
public class Category {

    public static final int NAME_MAX = 60;

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(nullable = false, unique = true, length = NAME_MAX)
    private String name;

    @Column(nullable = false)
    private int position;

    protected Category() {
    }

    public Category(UUID groupId, String name, int position) {
        this.groupId = groupId;
        this.name = name;
        this.position = position;
    }

    public UUID getId() {
        return id;
    }

    public UUID getGroupId() {
        return groupId;
    }

    public String getName() {
        return name;
    }

    public int getPosition() {
        return position;
    }

    public void rename(String name) {
        this.name = name;
    }

    /** Moves it to the end of another group. */
    public void moveTo(UUID groupId, int position) {
        this.groupId = groupId;
        this.position = position;
    }
}
