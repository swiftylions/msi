package ir.msi.entitlement.application;

import ir.msi.entitlement.domain.Entitlement;
import ir.msi.entitlement.infrastructure.EntitlementRepository;
import ir.msi.marketplace.application.PurchasedCoursesPort;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class PurchasedCourses implements PurchasedCoursesPort {

    private final EntitlementRepository entitlements;

    PurchasedCourses(EntitlementRepository entitlements) {
        this.entitlements = entitlements;
    }

    @Override
    public List<UUID> courseIdsOf(UUID accountId) {
        return entitlements.findByAccountIdAndStatusOrderByGrantedAtDesc(accountId, Entitlement.Status.ACTIVE).stream()
                .map(Entitlement::getCourseId)
                .distinct()
                .toList();
    }
}
