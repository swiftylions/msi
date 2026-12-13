package ir.msi.identity.infrastructure;

import ir.msi.identity.domain.UserAccount;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByPhone(String phone);

    boolean existsByPhone(String phone);

    List<UserAccount> findTop200ByOrderByCreatedAtDesc();
}
