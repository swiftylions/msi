package ir.msi.education.application;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** The fixed categories a course can be tagged with, read from categories.txt. */
@Component
public class Categories {

    private final List<String> names;

    Categories() throws IOException {
        this.names = new ClassPathResource("categories.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines()
                .map(String::strip)
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .toList();
    }

    public List<String> all() {
        return names;
    }

    void require(List<String> chosen) {
        if (!names.containsAll(chosen)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown category");
        }
    }
}
