package ir.msi.education.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** A heading the course categories are listed under, e.g. an instrument family. */
@Entity
@Table(schema = "education", name = "category_group")
public class CategoryGroup {

    public static final int NAME_MAX = 100;

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, unique = true, length = NAME_MAX)
    private String name;

    @Column(nullable = false)
    private int position;

    protected CategoryGroup() {
    }

    public CategoryGroup(String name, int position) {
        this.name = name;
        this.position = position;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void rename(String name) {
        this.name = name;
    }

    public int getPosition() {
        return position;
    }
}
