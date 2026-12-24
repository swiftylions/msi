package ir.msi.entitlement.application;

import ir.msi.entitlement.domain.Entitlement;
import ir.msi.entitlement.infrastructure.EntitlementRepository;
import ir.msi.marketplace.application.CourseStudentsPort;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class CourseStudents implements CourseStudentsPort {

    private final EntitlementRepository entitlements;

    CourseStudents(EntitlementRepository entitlements) {
        this.entitlements = entitlements;
    }

    /** Only bought access counts; a manual grant by staff does not make a course more popular. */
    @Override
    public Map<UUID, Long> studentCounts(Collection<UUID> courseIds) {
        Map<UUID, Long> counts = new HashMap<>();
        if (courseIds.isEmpty()) {
            return counts;
        }
        for (Object[] row : entitlements.countStudents(courseIds, Entitlement.Status.ACTIVE,
                Entitlement.Source.PURCHASE)) {
            counts.put((UUID) row[0], (Long) row[1]);
        }
        return counts;
    }

    @Override
    public boolean hasAccess(UUID accountId, UUID courseId) {
        return entitlements.existsByAccountIdAndCourseIdAndStatus(accountId, courseId, Entitlement.Status.ACTIVE);
    }
}
