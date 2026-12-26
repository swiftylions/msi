package ir.msi.commerce.application;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.marketplace.application.CollaboratorService.Share;
import ir.msi.paymentfinance.application.PaymentService.Payee;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SplitTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test
    void theOwnerKeepsTheRestAndTheAmountsAddUpExactly() {
        var payees = Split.payees(owner, 11_000_001, List.of(new Share(a, 3333), new Share(b, 2000)));
        assertThat(payees.getFirst().accountId()).isEqualTo(owner);
        assertThat(payees.stream().mapToLong(Payee::amountRial).sum()).isEqualTo(11_000_001);
        assertThat(payees.get(1).amountRial()).isEqualTo(11_000_001L * 3333 / 10_000);
        assertThat(payees.get(2).amountRial()).isEqualTo(2_200_000);
    }

    @Test
    void nobodyIsListedForNothingAndNoCollaboratorsMeansTheOwnerGetsAll() {
        assertThat(Split.payees(owner, 5, List.of())).containsExactly(new Payee(owner, 5));
        var tiny = Split.payees(owner, 5, List.of(new Share(a, 1)));
        assertThat(tiny).containsExactly(new Payee(owner, 5));
    }
}
