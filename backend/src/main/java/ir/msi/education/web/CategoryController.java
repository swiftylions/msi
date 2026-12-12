package ir.msi.education.web;

import ir.msi.education.application.Categories;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CategoryController {

    private final Categories categories;

    CategoryController(Categories categories) {
        this.categories = categories;
    }

    @GetMapping("/api/categories")
    List<Categories.Group> all() {
        return categories.groups();
    }
}
