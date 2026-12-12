package ir.msi.education.web;

import ir.msi.education.application.CourseService;
import ir.msi.education.domain.CourseDetails;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import ir.msi.identity.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

    record CourseRequest(@NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 60) String topic,
            @NotNull CourseType type, @NotNull CourseLevel level, @NotNull @Size(max = 5000) String description) {

        CourseDetails toDetails() {
            return new CourseDetails(title.strip(), topic.strip(), type, level, description.strip());
        }
    }

    record Created(UUID id) {
    }

    private final CourseService courses;

    CourseController(CourseService courses) {
        this.courses = courses;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created create(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody CourseRequest body) {
        return new Created(courses.create(me.accountId(), body.toDetails()));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody CourseRequest body) {
        courses.update(me.accountId(), id, body.toDetails());
    }
}
