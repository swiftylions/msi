package ir.msi.education.application;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** The fixed categories a course can be tagged with, read from categories.txt. */
@Component
public class Categories {

    public record Group(String name, List<String> categories) {
    }

    private final List<Group> groups = new ArrayList<>();

    Categories() throws IOException {
        for (String line : new ClassPathResource("categories.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines().map(String::strip).toList()) {
            if (line.startsWith("## ")) {
                groups.add(new Group(line.substring(3), new ArrayList<>()));
            } else if (!line.isEmpty() && !line.startsWith("#")) {
                groups.getLast().categories().add(line);
            }
        }
    }

    public List<Group> groups() {
        return groups;
    }

    /**
     * The subcategories a visitor's filter stands for: those named, plus everything in the named group.
     * Unknown names are refused rather than ignored.
     */
    public List<String> matching(String group, List<String> chosen) {
        require(chosen);
        List<String> matched = new ArrayList<>(chosen);
        if (!group.isEmpty()) {
            matched.addAll(groups.stream().filter(g -> g.name().equals(group)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown category"))
                    .categories());
        }
        return matched;
    }

    void require(List<String> chosen) {
        if (!groups.stream().flatMap(g -> g.categories().stream()).toList().containsAll(chosen)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown category");
        }
    }
}
