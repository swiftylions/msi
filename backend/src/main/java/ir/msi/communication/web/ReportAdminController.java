package ir.msi.communication.web;

import ir.msi.communication.application.ReportService;
import ir.msi.communication.application.ReportService.Listing;
import ir.msi.communication.domain.Report.Status;
import ir.msi.identity.AccountPrincipal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** /api/admin/** is restricted to ADMIN and OWNER in SecurityConfig. */
@RestController
class ReportAdminController {

    record Decision(Status status) {
    }

    private final ReportService reports;

    ReportAdminController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/api/admin/reports")
    Listing list(@RequestParam(defaultValue = "true") boolean open, @RequestParam(defaultValue = "0") int page) {
        if (page < 0 || page > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return reports.list(open, page);
    }

    @PutMapping("/api/admin/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @RequestBody Decision body) {
        if (body.status() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        reports.decide(me.accountId(), id, body.status());
    }
}
