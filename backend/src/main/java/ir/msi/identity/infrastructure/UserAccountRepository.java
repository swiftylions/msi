package ir.msi.identity.infrastructure;

import ir.msi.identity.domain.UserAccount;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByPhone(String phone);

    boolean existsByPhone(String phone);

    /** Includes soft-deleted rows so a historical phone identity cannot be reused. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM identity.user_account WHERE phone = ?1)", nativeQuery = true)
    boolean existsByPhoneIncludingDeleted(String phone);

    List<UserAccount> findTop200ByOrderByCreatedAtDesc();
}
