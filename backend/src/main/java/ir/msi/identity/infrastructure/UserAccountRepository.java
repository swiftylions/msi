package ir.msi.identity.infrastructure;

import ir.msi.identity.domain.UserAccount;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByPhone(String phone);

    boolean existsByPhone(String phone);

    List<UserAccount> findTop200ByOrderByCreatedAtDesc();

    @Query(value = "select exists(select 1 from identity.user_account where phone = :phone)", nativeQuery = true)
    boolean existsByPhoneIncludingDeleted(@Param("phone") String phone);
}
