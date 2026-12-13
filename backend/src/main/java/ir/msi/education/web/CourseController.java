package ir.msi.education.web;

import ir.msi.education.application.CourseInput;
import ir.msi.education.application.CourseService;
import ir.msi.identity.AccountPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses")
class CourseController {
    record Created(UUID id) {}
    private final CourseService courses;
    CourseController(CourseService courses) { this.courses = courses; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Created create(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody CourseInput body) {
        return new Created(courses.create(me.accountId(), body.toDetails()));
    }
    @PutMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody CourseInput body) {
        courses.update(me.accountId(), id, body.toDetails());
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        courses.softDeleteOwned(me.accountId(), id);
    }
}
