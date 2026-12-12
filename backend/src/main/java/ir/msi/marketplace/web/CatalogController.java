package ir.msi.marketplace.web;

import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import ir.msi.marketplace.application.CatalogService;
import ir.msi.marketplace.application.CatalogService.PublicCourse;
import ir.msi.marketplace.application.CatalogService.Results;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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

    CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    Results search(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) CourseType type,
            @RequestParam(required = false) CourseLevel level,
            @RequestParam(defaultValue = "0") int page) {
        if (q.length() > 100 || page < 0 || page > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return catalog.search(q, type, level, page);
    }

    @GetMapping("/{id}")
    PublicCourse course(@PathVariable UUID id) {
        return catalog.course(id);
    }
}
