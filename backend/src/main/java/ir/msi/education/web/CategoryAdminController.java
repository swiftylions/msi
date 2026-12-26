package ir.msi.education.web;

import ir.msi.education.application.CategoryAdmin;
import ir.msi.education.application.CategoryAdmin.AdminGroup;
import ir.msi.education.application.CategoryAdmin.Created;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** OWNER only (SecurityConfig). */
@RestController
class CategoryAdminController {

    record Name(@NotBlank String name) {
    }

    /** Either part may be missing: rename, move to another group, or both. */
    record Change(String name, UUID groupId) {
    }

    private final CategoryAdmin admin;

    CategoryAdminController(CategoryAdmin admin) {
        this.admin = admin;
    }

    @GetMapping("/api/admin/categories")
    List<AdminGroup> list() {
        return admin.list();
    }

    @PostMapping("/api/admin/category-groups")
    @ResponseStatus(HttpStatus.CREATED)
    Created createGroup(@Valid @RequestBody Name body) {
        return admin.createGroup(body.name());
    }

    @PutMapping("/api/admin/category-groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameGroup(@PathVariable UUID id, @Valid @RequestBody Name body) {
        admin.renameGroup(id, body.name());
    }

    @DeleteMapping("/api/admin/category-groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteGroup(@PathVariable UUID id) {
        admin.deleteGroup(id);
    }

    @PostMapping("/api/admin/category-groups/{id}/categories")
    @ResponseStatus(HttpStatus.CREATED)
    Created createCategory(@PathVariable UUID id, @Valid @RequestBody Name body) {
        return admin.createCategory(id, body.name());
    }

    @PutMapping("/api/admin/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable UUID id, @RequestBody Change body) {
        admin.updateCategory(id, body.name(), body.groupId());
    }

    @DeleteMapping("/api/admin/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        admin.deleteCategory(id);
    }
}
