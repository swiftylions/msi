package ir.msi.entitlement.infrastructure;

import ir.msi.entitlement.domain.Entitlement;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EntitlementRepository extends JpaRepository<Entitlement, UUID> {

    java.util.Optional<Entitlement> findBySourceTypeAndSourceRef(Entitlement.Source sourceType, UUID sourceRef);

    boolean existsByAccountIdAndCourseIdAndStatus(UUID accountId, UUID courseId, Entitlement.Status status);

    List<Entitlement> findByAccountIdAndStatusOrderByGrantedAtDesc(UUID accountId, Entitlement.Status status);

    void deleteByCourseId(UUID courseId);

    List<Entitlement> findTop200ByStatusOrderByGrantedAtDesc(Entitlement.Status status);

    /** Rows of course id and number of distinct accounts with active access that came from a purchase. */
    @Query("""
            select e.courseId, count(distinct e.accountId) from Entitlement e
            where e.courseId in :courseIds and e.status = :status and e.sourceType = :source
            group by e.courseId""")
    List<Object[]> countStudents(Collection<UUID> courseIds, Entitlement.Status status, Entitlement.Source source);
}
