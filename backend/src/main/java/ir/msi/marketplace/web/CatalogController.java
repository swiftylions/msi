package ir.msi.marketplace.web;

import ir.msi.education.application.Categories;
import ir.msi.education.application.CourseSearch;
import ir.msi.education.application.CourseSearch.Length;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseTier;
import ir.msi.education.domain.CourseType;
import ir.msi.identity.AccountPrincipal;
import ir.msi.marketplace.application.CatalogService;
import ir.msi.marketplace.application.CatalogService.PublicCourse;
import ir.msi.marketplace.application.CatalogService.Results;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/catalog")
class CatalogController {

    private final CatalogService catalog;
    private final Categories categories;

    CatalogController(CatalogService catalog, Categories categories) {
        this.catalog = catalog;
        this.categories = categories;
    }

    @GetMapping
    Results search(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) CourseType type,
            @RequestParam(required = false) CourseLevel level,
            @RequestParam(required = false) List<CourseTier> tier,
            @RequestParam(defaultValue = "") String group,
            @RequestParam(required = false) List<String> category,
            @RequestParam(required = false) Length duration,
            @RequestParam(required = false) CourseSearch.Order sort,
            @RequestParam(defaultValue = "0") int page) {
        if (q.length() > 100 || page < 0 || page > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var topics = categories.matching(group, category == null ? List.of() : category);
        return catalog.search(new CourseSearch(q, type, level, tier == null ? List.of() : tier, topics, duration,
                sort == null ? CourseSearch.Order.NEWEST : sort), page);
    }

    /** Where /username/courses/number leads: the course id, which the page then uses for everything else. */
    @GetMapping("/by/{username}/{number}")
    Map<String, UUID> idOf(@PathVariable String username, @PathVariable int number) {
        return Map.of("id", catalog.idOf(username.toLowerCase(java.util.Locale.ROOT), number));
    }

    @GetMapping("/{id}")
    PublicCourse course(@PathVariable UUID id) {
        return catalog.course(id);
    }

    /** Free for everyone, for lessons the owner marked as preview in a published course. */
    @GetMapping("/{id}/lessons/{lessonId}/preview")
    ResponseEntity<?> preview(@PathVariable UUID id, @PathVariable UUID lessonId,
            @RequestParam(required = false) String as) {
        return catalog.preview(id, lessonId).respond(as);
    }

    /** Also serves the owner's and the reviewer's preview before publication; {@code me} is null for visitors. */
    @GetMapping("/{id}/cover")
    ResponseEntity<Resource> cover(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        boolean reviewer = me != null && me.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_OWNER"));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .body(catalog.cover(id, me == null ? null : me.accountId(), reviewer));
    }
}
