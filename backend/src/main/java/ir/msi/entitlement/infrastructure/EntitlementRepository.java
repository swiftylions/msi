package ir.msi.entitlement.infrastructure;

import ir.msi.entitlement.domain.Entitlement;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntitlementRepository extends JpaRepository<Entitlement, UUID> {

    boolean existsByAccountIdAndCourseIdAndStatus(UUID accountId, UUID courseId, Entitlement.Status status);

    List<Entitlement> findByAccountIdAndStatusOrderByGrantedAtDesc(UUID accountId, Entitlement.Status status);

    List<Entitlement> findTop200ByStatusOrderByGrantedAtDesc(Entitlement.Status status);
}
