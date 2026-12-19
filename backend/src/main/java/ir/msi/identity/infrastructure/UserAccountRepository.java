package ir.msi.identity.infrastructure;

import ir.msi.identity.domain.AccountStatus;
import ir.msi.identity.domain.UserAccount;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByPhone(String phone);

    boolean existsByPhone(String phone);

    boolean existsByIdAndStatus(UUID id, AccountStatus status);

    @Query("select a.id from UserAccount a where a.status <> ir.msi.identity.domain.AccountStatus.ACTIVE")
    Set<UUID> findInactiveIds();

    List<UserAccount> findTop200ByOrderByCreatedAtDesc();
}
