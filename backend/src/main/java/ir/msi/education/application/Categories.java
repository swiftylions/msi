package ir.msi.education.application;

import ir.msi.education.domain.Category;
import ir.msi.education.domain.CategoryGroup;
import ir.msi.education.infrastructure.CategoryGroupRepository;
import ir.msi.education.infrastructure.CategoryRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The categories a course can be tagged with; the owner edits them (see {@link CategoryAdmin}). */
@Component
@Transactional(readOnly = true)
public class Categories {

    public record Group(String name, List<String> categories) {
    }

    private final CategoryGroupRepository groups;
    private final CategoryRepository categories;

    Categories(CategoryGroupRepository groups, CategoryRepository categories) {
        this.groups = groups;
        this.categories = categories;
    }

    /** Groups and their categories in the order the owner set. */
    public List<Group> groups() {
        Map<UUID, List<String>> byGroup = new LinkedHashMap<>();
        List<CategoryGroup> all = groups.findAllByOrderByPositionAscNameAsc();
        all.forEach(g -> byGroup.put(g.getId(), new ArrayList<>()));
        for (Category c : categories.findAllByOrderByPositionAscNameAsc()) {
            byGroup.get(c.getGroupId()).add(c.getName());
        }
        return all.stream().map(g -> new Group(g.getName(), byGroup.get(g.getId()))).toList();
    }

    /**
     * The subcategories a visitor's filter stands for: those named, plus everything in the named group.
     * Unknown names are refused rather than ignored.
     */
    public List<String> matching(String group, List<String> chosen) {
        require(chosen);
        List<String> matched = new ArrayList<>(chosen);
        if (!group.isEmpty()) {
            CategoryGroup found = groups.findByName(group)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown category"));
            categories.findByGroupId(found.getId()).forEach(c -> matched.add(c.getName()));
        }
        return matched;
    }

    void require(List<String> chosen) {
        List<String> distinct = chosen.stream().distinct().toList();
        if (!distinct.isEmpty() && categories.countByNameIn(distinct) != distinct.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown category");
        }
    }
}
