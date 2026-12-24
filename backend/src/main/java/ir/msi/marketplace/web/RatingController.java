package ir.msi.marketplace.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.marketplace.application.RatingService;
import ir.msi.marketplace.application.RatingService.Listing;
import ir.msi.marketplace.application.RatingService.Mine;
import ir.msi.marketplace.application.RatingService.StaffListing;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Public list; buyers write their own; /api/admin/** is restricted to ADMIN and OWNER in SecurityConfig. */
@RestController
class RatingController {

    record Write(@Min(1) @Max(5) int rating, @Size(max = 2000) String comment) {
    }

    /** 1 = helpful, -1 = not helpful. */
    record Vote(int vote) {
    }

    record Removal(@Size(max = 500) String reason) {
    }

    private final RatingService ratings;

    RatingController(RatingService ratings) {
        this.ratings = ratings;
    }

    @GetMapping("/api/catalog/{courseId}/ratings")
    Listing list(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @RequestParam(defaultValue = "0") int page) {
        return ratings.list(courseId, checked(page), me == null ? null : me.accountId());
    }

    @PutMapping("/api/rating-votes/{ratingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void vote(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID ratingId,
            @Valid @RequestBody Vote body) {
        ratings.vote(me.accountId(), ratingId, body.vote());
    }

    @DeleteMapping("/api/rating-votes/{ratingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unvote(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID ratingId) {
        ratings.unvote(me.accountId(), ratingId);
    }

    @GetMapping("/api/my-ratings/{courseId}")
    Mine mine(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        return ratings.mine(me.accountId(), courseId);
    }

    @PutMapping("/api/my-ratings/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId,
            @Valid @RequestBody Write body) {
        ratings.save(me.accountId(), courseId, body.rating(), body.comment());
    }

    @DeleteMapping("/api/my-ratings/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteOwn(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID courseId) {
        ratings.deleteOwn(me.accountId(), courseId);
    }

    @GetMapping("/api/admin/ratings")
    StaffListing forStaff(@RequestParam(defaultValue = "0") int page) {
        return ratings.forStaff(checked(page));
    }

    @DeleteMapping("/api/admin/ratings/{ratingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID ratingId,
            @Valid @RequestBody(required = false) Removal body) {
        ratings.remove(me.accountId(), ratingId, body == null ? null : body.reason());
    }

    private static int checked(int page) {
        if (page < 0 || page > 1000) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(400));
        }
        return page;
    }
}
