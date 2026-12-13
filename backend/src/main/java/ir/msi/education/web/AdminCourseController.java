package ir.msi.education.web;

import ir.msi.education.application.CourseService;
import ir.msi.education.domain.CourseDetails;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin routes are restricted to ADMIN and OWNER in SecurityConfig. */
@RestController
class AdminCourseController {

    record CourseRow(UUID id, UUID ownerAccountId, CourseDetails details, Instant createdAt) {
    }

    private final CourseService courses;

    AdminCourseController(CourseService courses) {
        this.courses = courses;
    }

    @GetMapping("/api/admin/courses")
    List<CourseRow> list() {
        return courses.allActive().stream()
                .map(c -> new CourseRow(c.getId(), c.getOwnerAccountId(), c.details(), c.getCreatedAt()))
                .toList();
    }

    @DeleteMapping("/api/admin/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        courses.softDeleteByStaff(id);
    }
}
