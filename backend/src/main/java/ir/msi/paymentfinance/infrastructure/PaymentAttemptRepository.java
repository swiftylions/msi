package ir.msi.paymentfinance.infrastructure;

import ir.msi.paymentfinance.domain.PaymentAttempt;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, UUID> {

    List<PaymentAttempt> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    boolean existsByGatewayAndRefNumAndIdNot(String gateway, String refNum, UUID id);

    List<PaymentAttempt> findTop200ByDispositionInOrStateOrderByCreatedAtAsc(
            Collection<PaymentAttempt.Disposition> dispositions, PaymentAttempt.State state);
}
