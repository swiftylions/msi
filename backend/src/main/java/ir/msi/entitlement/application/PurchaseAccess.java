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

    public void grant(UUID accountId, UUID courseId, UUID orderId) {
        entitlements.saveAndFlush(Entitlement.purchase(accountId, courseId, orderId));
    }
}
