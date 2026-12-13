package ir.msi.entitlement.application;

import ir.msi.education.application.CourseService;
import ir.msi.education.domain.Course;
import ir.msi.entitlement.domain.Entitlement;
import ir.msi.entitlement.domain.Entitlement.Status;
import ir.msi.entitlement.infrastructure.EntitlementRepository;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.marketplace.application.CatalogService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Staff giving and taking back access by hand. */
@Service
@Transactional
public class GrantService {

    public record Grant(UUID id, UUID courseId, String courseTitle, String phone, String source, Instant grantedAt) {
    }

    private final EntitlementRepository entitlements;
    private final CourseService courses;
    private final CatalogService catalog;
    private final UserAdministrationService accounts;

    GrantService(EntitlementRepository entitlements, CourseService courses, CatalogService catalog,
            UserAdministrationService accounts) {
        this.entitlements = entitlements;
        this.courses = courses;
        this.catalog = catalog;
        this.accounts = accounts;
    }

    public void grant(UUID staffId, String phone, UUID courseId) {
        if (!catalog.isApproved(courseId) || courses.find(courseId).filter(c -> !c.isSuspended()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "course is not published");
        }
        UUID accountId = accounts.activeIdByPhone(phone)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no such account"));
        if (entitlements.existsByAccountIdAndCourseIdAndStatus(accountId, courseId, Status.ACTIVE)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already has access");
        }
        entitlements.save(Entitlement.adminGrant(accountId, courseId, staffId));
    }

    /** Only hand-given access; bought access ends through a refund. */
    public void revoke(UUID staffId, UUID grantId) {
        Entitlement entitlement = entitlements.findById(grantId)
                .filter(e -> e.getStatus() == Status.ACTIVE && e.getSourceType() == Entitlement.Source.ADMIN_GRANT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        entitlement.revoke(staffId);
    }

    @Transactional(readOnly = true)
    public List<Grant> active() {
        List<Entitlement> found = entitlements.findTop200ByStatusOrderByGrantedAtDesc(Status.ACTIVE);
        var phones = accounts.phones(found.stream().map(Entitlement::getAccountId).distinct().toList());
        return found.stream()
                .map(e -> new Grant(e.getId(), e.getCourseId(),
                        courses.find(e.getCourseId()).map(Course::details).map(d -> d.title()).orElse("—"),
                        phones.get(e.getAccountId()), e.getSourceType().name(), e.getGrantedAt()))
                .toList();
    }
}
