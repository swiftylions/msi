package ir.msi.education.infrastructure;

import ir.msi.education.domain.Category;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findAllByOrderByPositionAscNameAsc();

    List<Category> findByGroupId(UUID groupId);

    Optional<Category> findByName(String name);

    long countByNameIn(Collection<String> names);

    @Query("select coalesce(max(c.position), -1) from Category c where c.groupId = :groupId")
    int lastPosition(UUID groupId);

    /** Rows of category name and how many courses carry it. */
    @Query(value = "select name, count(*) from education.course_topic group by name", nativeQuery = true)
    List<Object[]> courseCounts();

    /** A deleted category simply disappears from the courses that had it; the courses stay. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from education.course_topic where name = :name", nativeQuery = true)
    int removeFromCourses(String name);

    /** Courses keep the category by name, so a rename has to follow them. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update education.course_topic set name = :to where name = :from", nativeQuery = true)
    int renameOnCourses(String from, String to);
}
