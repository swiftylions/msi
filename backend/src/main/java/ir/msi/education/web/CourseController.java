package ir.msi.education.web;

import ir.msi.education.application.CourseInput;
import ir.msi.education.application.CourseService;
import ir.msi.education.application.CourseLifecycleService;
import ir.msi.education.application.CoverService;
import ir.msi.identity.AccountPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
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

    record Created(UUID id) {
    }

    private final CourseService courses;
    private final CoverService covers;
    private final CourseLifecycleService lifecycle;

    CourseController(CourseService courses, CoverService covers, CourseLifecycleService lifecycle) {
        this.courses = courses;
        this.covers = covers;
        this.lifecycle = lifecycle;
    }

    /** The request body is the image itself. */
    @PutMapping(path = "/{id}/cover", consumes = {"image/jpeg", "image/png"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cover(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, HttpServletRequest request)
            throws IOException {
        covers.upload(me.accountId(), id, request.getInputStream());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.trash(me.accountId(), id);
    }

    @PostMapping("/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.archive(me.accountId(), id);
    }

    @PostMapping("/{id}/unarchive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unarchive(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        lifecycle.unarchive(me.accountId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created create(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody CourseInput body) {
        return new Created(courses.create(me.accountId(), body.toDetails()));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody CourseInput body) {
        courses.update(me.accountId(), id, body.toDetails());
    }
}
