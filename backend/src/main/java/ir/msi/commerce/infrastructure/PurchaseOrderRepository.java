package ir.msi.commerce.infrastructure;

import ir.msi.commerce.domain.PurchaseOrder;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {

    /** Serialises everything that decides about one order, such as two callbacks at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> lock(UUID id);

    List<PurchaseOrder> findTop100ByStatusInOrderByPaidAtDesc(java.util.Collection<PurchaseOrder.Status> statuses);

    /** Finance report: sales (paid or since refunded) in a time window, newest first. */
    @Query("select o from PurchaseOrder o where o.status in :statuses and o.paidAt >= :from and o.paidAt < :to "
            + "order by o.paidAt desc, o.id desc")
    List<PurchaseOrder> sold(java.util.Collection<PurchaseOrder.Status> statuses, java.time.Instant from,
            java.time.Instant to, org.springframework.data.domain.Pageable page);

    List<PurchaseOrder> findByCourseIdAndStatus(UUID courseId, PurchaseOrder.Status status);

    List<PurchaseOrder> findByBuyerAccountIdAndCourseId(UUID buyerAccountId, UUID courseId);

    /** Held to the end of the transaction, so two orders of one buyer for one course cannot both be applied. */
    @Query(value = "select count(*) from pg_advisory_xact_lock(hashtextextended(:key, 0))", nativeQuery = true)
    long lockPurchase(String key);
}
