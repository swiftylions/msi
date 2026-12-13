package ir.msi.identity.infrastructure;

import ir.msi.identity.domain.AccountEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountEventRepository extends JpaRepository<AccountEvent, UUID> {
}
