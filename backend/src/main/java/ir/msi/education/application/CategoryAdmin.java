package ir.msi.education.application;

import ir.msi.education.domain.Category;
import ir.msi.education.domain.CategoryGroup;
import ir.msi.education.domain.PersianText;
import ir.msi.education.infrastructure.CategoryGroupRepository;
import ir.msi.education.infrastructure.CategoryRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Add, rename, move and delete categories and their groups. Courses carry a category by name, so a rename
 * follows them, and a category or group that courses still use cannot be deleted.
 */
@Service
@Transactional
public class CategoryAdmin {

    public record AdminCategory(UUID id, String name, long courses) {
    }

    public record AdminGroup(UUID id, String name, List<AdminCategory> categories) {
    }

    public record Created(UUID id, String name) {
    }

    private final CategoryGroupRepository groups;
    private final CategoryRepository categories;

    CategoryAdmin(CategoryGroupRepository groups, CategoryRepository categories) {
        this.groups = groups;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<AdminGroup> list() {
        Map<String, Long> counts = new HashMap<>();
        categories.courseCounts().forEach(row -> counts.put((String) row[0], ((Number) row[1]).longValue()));
        List<Category> all = categories.findAllByOrderByPositionAscNameAsc();
        return groups.findAllByOrderByPositionAscNameAsc().stream()
                .map(g -> new AdminGroup(g.getId(), g.getName(), all.stream()
                        .filter(c -> c.getGroupId().equals(g.getId()))
                        .map(c -> new AdminCategory(c.getId(), c.getName(), counts.getOrDefault(c.getName(), 0L)))
                        .toList()))
                .toList();
    }

    public Created createGroup(String name) {
        String clean = clean(name, CategoryGroup.NAME_MAX);
        groups.findByName(clean).ifPresent(g -> conflict("a group with this name exists"));
        CategoryGroup group = groups.saveAndFlush(new CategoryGroup(clean, groups.lastPosition() + 1));
        return new Created(group.getId(), group.getName());
    }

    public void renameGroup(UUID id, String name) {
        CategoryGroup group = group(id);
        String clean = clean(name, CategoryGroup.NAME_MAX);
        groups.findByName(clean).filter(other -> !other.getId().equals(id))
                .ifPresent(g -> conflict("a group with this name exists"));
        group.rename(clean);
        groups.flush();
    }

    /** Deletes the group and its categories, but only when no course uses any of them. */
    public void deleteGroup(UUID id) {
        CategoryGroup group = group(id);
        List<Category> inside = categories.findByGroupId(id);
        long used = inside.stream().mapToLong(c -> categories.coursesWith(c.getName())).sum();
        if (used > 0) {
            conflict("courses still use categories of this group");
        }
        categories.deleteAll(inside);
        categories.flush();
        groups.delete(group);
    }

    public Created createCategory(UUID groupId, String name) {
        group(groupId);
        String clean = clean(name, Category.NAME_MAX);
        categories.findByName(clean).ifPresent(c -> conflict("a category with this name exists"));
        Category category = categories.saveAndFlush(new Category(groupId, clean, categories.lastPosition(groupId) + 1));
        return new Created(category.getId(), category.getName());
    }

    /** A new name and/or a new group (the category goes to the end of it); null leaves a part as it is. */
    public void updateCategory(UUID id, String name, UUID groupId) {
        Category category = categories.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String oldName = category.getName();
        if (name != null) {
            String clean = clean(name, Category.NAME_MAX);
            if (!clean.equals(oldName)) {
                categories.findByName(clean).ifPresent(c -> conflict("a category with this name exists"));
                category.rename(clean);
                categories.saveAndFlush(category);
                categories.renameOnCourses(oldName, clean);
            }
        }
        if (groupId != null && !groupId.equals(category.getGroupId())) {
            group(groupId);
            category.moveTo(groupId, categories.lastPosition(groupId) + 1);
            categories.saveAndFlush(category);
        }
    }

    public void deleteCategory(UUID id) {
        Category category = categories.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (categories.coursesWith(category.getName()) > 0) {
            conflict("courses still use this category");
        }
        categories.delete(category);
    }

    private CategoryGroup group(UUID id) {
        return groups.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static String clean(String name, int max) {
        String text = name == null ? "" : PersianText.normalize(name.strip().replaceAll("\\s+", " "));
        if (text.isEmpty() || text.length() > max || text.startsWith("#")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name must be 1 to " + max + " characters");
        }
        return text;
    }

    private static void conflict(String why) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, why);
    }
}
