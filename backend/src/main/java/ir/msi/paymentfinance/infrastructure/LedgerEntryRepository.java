package ir.msi.paymentfinance.infrastructure;

import ir.msi.paymentfinance.domain.LedgerEntry;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    java.util.List<LedgerEntry> findByOrderIdOrderByCreatedAtAscIdAsc(UUID orderId);
}
