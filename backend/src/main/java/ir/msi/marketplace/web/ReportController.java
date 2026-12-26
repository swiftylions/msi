package ir.msi.marketplace.web;

import ir.msi.communication.application.ReportService;
import ir.msi.communication.domain.Report.Reason;
import ir.msi.communication.domain.Report.TargetKind;
import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.domain.Username;
import ir.msi.marketplace.application.CatalogService;
import ir.msi.marketplace.application.RatingService;
import ir.msi.marketplace.application.ReportTarget;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Signed-in people report a profile (by username), a course or a rating (by id). This module knows the three things
 * and who owns them; the communication module keeps the reports.
 */
@RestController
class ReportController {

    record Request(@NotNull TargetKind kind, @NotBlank @Size(max = 64) String target, @NotNull Reason reason,
            @Size(max = 500) String note) {
    }

    private final ReportService reports;
    private final ProfileService profiles;
    private final CatalogService catalog;
    private final RatingService ratings;

    ReportController(ReportService reports, ProfileService profiles, CatalogService catalog, RatingService ratings) {
        this.reports = reports;
        this.profiles = profiles;
        this.catalog = catalog;
        this.ratings = ratings;
    }

    @PostMapping("/api/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody Request body) {
        UUID targetId;
        Optional<ReportTarget> target;
        switch (body.kind()) {
            case PROFILE -> {
                Optional<UserProfile> profile = Username.normalize(body.target()).flatMap(profiles::byUsername);
                targetId = profile.map(UserProfile::getAccountId).orElse(null);
                target = profile.map(p -> new ReportTarget(p.getAccountId(), "@" + p.getUsername()));
            }
            case COURSE -> {
                targetId = id(body.target());
                target = catalog.courseForReport(targetId);
            }
            case RATING -> {
                targetId = id(body.target());
                target = ratings.ratingForReport(targetId);
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        ReportTarget found = target.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (found.ownerAccountId().equals(me.accountId())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "own content");
        }
        reports.submit(me.accountId(), body.kind(), targetId, found.label(), body.reason(), body.note());
    }

    private static UUID id(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
