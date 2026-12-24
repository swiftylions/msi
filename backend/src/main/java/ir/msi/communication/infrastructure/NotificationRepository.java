package ir.msi.communication.infrastructure;

import ir.msi.communication.domain.Notification;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Slice<Notification> findByAccountId(UUID accountId, Pageable page);

    long countByAccountIdAndReadAtIsNull(UUID accountId);

    Optional<Notification> findByIdAndAccountId(UUID id, UUID accountId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.accountId = :accountId and n.readAt is null")
    int markAllRead(UUID accountId, Instant now);
}
