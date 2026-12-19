package ir.msi.marketplace.web;

import ir.msi.education.application.CourseInput;
import ir.msi.identity.AccountPrincipal;
import ir.msi.marketplace.application.ReviewService;
import ir.msi.marketplace.application.ReviewService.CourseState;
import ir.msi.marketplace.application.ReviewService.Reviewer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Everything under /api/admin is restricted to ADMIN and OWNER in SecurityConfig. */
@RestController
class ReviewController {

    record Approval(@Valid CourseInput course, @Size(max = 1000) String note) {
    }

    record Reason(@NotBlank @Size(max = 1000) String note) {
    }

    private final ReviewService reviews;

    ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/api/my-courses")
    List<CourseState> mine(@AuthenticationPrincipal AccountPrincipal me) {
        return reviews.coursesOf(me.accountId());
    }

    @GetMapping("/api/my-courses/{id}")
    CourseState one(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return reviews.courseOf(me.accountId(), id);
    }

    /** Reserved for ADMIN and OWNER by the /api/admin rule in SecurityConfig. */
    @GetMapping("/api/admin/courses/{id}/state")
    CourseState oneForStaff(@PathVariable UUID id) {
        return reviews.courseForStaff(id);
    }

    @PostMapping("/api/my-courses/{id}/submit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submit(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        reviews.submit(me.accountId(), id);
    }

    @GetMapping("/api/admin/reviews")
    List<CourseState> pending() {
        return reviews.pending();
    }

    @PostMapping("/api/admin/reviews/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody(required = false) Approval body) {
        var corrected = body == null || body.course() == null ? null : body.course().toDetails();
        var note = body == null || body.note() == null || body.note().isBlank() ? null : body.note().strip();
        reviews.approve(reviewer(me), id, corrected, note);
    }

    @PostMapping("/api/admin/reviews/{id}/request-changes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void requestChanges(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody Reason body) {
        reviews.requestChanges(reviewer(me), id, body.note().strip());
    }

    @PostMapping("/api/admin/reviews/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody Reason body) {
        reviews.reject(reviewer(me), id, body.note().strip());
    }

    private static Reviewer reviewer(AccountPrincipal me) {
        return new Reviewer(me.accountId(),
                me.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER")));
    }
}
