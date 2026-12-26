package ir.msi.entitlement.application;

import ir.msi.entitlement.domain.Entitlement;
import ir.msi.entitlement.domain.Entitlement.Status;
import ir.msi.entitlement.infrastructure.EntitlementRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What buying needs from this module. */
@Service
@Transactional
public class PurchaseAccess {

    private final EntitlementRepository entitlements;

    PurchaseAccess(EntitlementRepository entitlements) {
        this.entitlements = entitlements;
    }

    @Transactional(readOnly = true)
    public boolean has(UUID accountId, UUID courseId) {
        return entitlements.existsByAccountIdAndCourseIdAndStatus(accountId, courseId, Status.ACTIVE);
    }

    /** Ends the access one order gave; a later purchase can open the course again. */
    public void revoke(UUID orderId, UUID staffId) {
        entitlements.findBySourceTypeAndSourceRef(Entitlement.Source.PURCHASE, orderId)
                .ifPresent(e -> e.revoke(staffId));
        entitlements.flush();
    }

    public void grant(UUID accountId, UUID courseId, UUID orderId) {
        entitlements.saveAndFlush(Entitlement.purchase(accountId, courseId, orderId));
    }

    /** For a course that is removed for good: every access to it goes, whatever gave it. */
    public void removeAll(UUID courseId) {
        entitlements.deleteByCourseId(courseId);
        entitlements.flush();
    }
}
