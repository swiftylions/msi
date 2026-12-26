package ir.msi.paymentfinance;

import static ir.msi.paymentfinance.domain.LedgerEntry.Type.FEE_REVERSAL;
import static ir.msi.paymentfinance.domain.LedgerEntry.Type.OBLIGATION_REVERSAL;
import static ir.msi.paymentfinance.domain.LedgerEntry.Type.PLATFORM_FEE;
import static ir.msi.paymentfinance.domain.LedgerEntry.Type.RECEIPT_REVERSAL;
import static ir.msi.paymentfinance.domain.LedgerEntry.Type.SALE_RECEIPT;
import static ir.msi.paymentfinance.domain.LedgerEntry.Type.SELLER_OBLIGATION;
import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.paymentfinance.application.PaymentService;
import ir.msi.paymentfinance.domain.LedgerEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LedgerConsistencyTest {

    private final UUID order = UUID.randomUUID();
    private final UUID platform = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final UUID buyer = UUID.randomUUID();

    private LedgerEntry row(LedgerEntry.Type type, UUID account, long amount) {
        return new LedgerEntry(order, type, account, amount, type + ":" + UUID.randomUUID());
    }

    private List<LedgerEntry> sale() {
        return new ArrayList<>(List.of(row(SALE_RECEIPT, buyer, 100), row(PLATFORM_FEE, platform, 20),
                row(SELLER_OBLIGATION, seller, 80)));
    }

    private List<LedgerEntry> refunded() {
        var rows = sale();
        rows.addAll(List.of(row(RECEIPT_REVERSAL, buyer, -100), row(FEE_REVERSAL, platform, -20),
                row(OBLIGATION_REVERSAL, seller, -80)));
        return rows;
    }

    @Test
    void aSoundSaleAndASoundRefundAreConsistent() {
        assertThat(PaymentService.consistent(sale())).isTrue();
        assertThat(PaymentService.consistent(refunded())).isTrue();
    }

    @Test
    void aReversalOnTheWrongAccountIsNotConsistent() {
        var rows = sale();
        rows.addAll(List.of(row(RECEIPT_REVERSAL, buyer, -100), row(FEE_REVERSAL, platform, -20),
                row(OBLIGATION_REVERSAL, platform, -80)));
        assertThat(PaymentService.consistent(rows)).isFalse();
    }

    @Test
    void aReversalOfTheWrongAmountIsNotConsistent() {
        var rows = sale();
        rows.addAll(List.of(row(RECEIPT_REVERSAL, buyer, -100), row(FEE_REVERSAL, platform, -30),
                row(OBLIGATION_REVERSAL, seller, -70)));
        assertThat(PaymentService.consistent(rows)).isFalse();
    }

    @Test
    void aPartialOrDoubledReversalIsNotConsistent() {
        var partial = sale();
        partial.add(row(RECEIPT_REVERSAL, buyer, -100));
        assertThat(PaymentService.consistent(partial)).isFalse();

        var doubled = refunded();
        doubled.add(row(OBLIGATION_REVERSAL, seller, -80));
        assertThat(PaymentService.consistent(doubled)).isFalse();
    }

    @Test
    void aSaleWhoseNumbersDoNotAddUpOrIsIncompleteIsNotConsistent() {
        var off = new ArrayList<>(List.of(row(SALE_RECEIPT, buyer, 100), row(PLATFORM_FEE, platform, 20),
                row(SELLER_OBLIGATION, seller, 70)));
        assertThat(PaymentService.consistent(off)).isFalse();
        assertThat(PaymentService.consistent(sale().subList(0, 2))).isFalse();
    }

    @Test
    void aSaleSharedBetweenSeveralPeopleIsConsistentOnlyWhileEachPartIsTakenBackOnce() {
        UUID other = UUID.randomUUID();
        var shared = new ArrayList<>(List.of(row(SALE_RECEIPT, buyer, 100), row(PLATFORM_FEE, platform, 20),
                row(SELLER_OBLIGATION, seller, 50), row(SELLER_OBLIGATION, other, 30)));
        assertThat(PaymentService.consistent(shared)).isTrue();

        var refunded = new ArrayList<>(shared);
        refunded.addAll(List.of(row(RECEIPT_REVERSAL, buyer, -100), row(FEE_REVERSAL, platform, -20),
                row(OBLIGATION_REVERSAL, other, -30), row(OBLIGATION_REVERSAL, seller, -50)));
        assertThat(PaymentService.consistent(refunded)).isTrue();

        var oneLeftOut = new ArrayList<>(shared);
        oneLeftOut.addAll(List.of(row(RECEIPT_REVERSAL, buyer, -100), row(FEE_REVERSAL, platform, -20),
                row(OBLIGATION_REVERSAL, seller, -50)));
        assertThat(PaymentService.consistent(oneLeftOut)).isFalse();

        var twiceForOne = new ArrayList<>(shared);
        twiceForOne.addAll(List.of(row(RECEIPT_REVERSAL, buyer, -100), row(FEE_REVERSAL, platform, -20),
                row(OBLIGATION_REVERSAL, seller, -50), row(OBLIGATION_REVERSAL, seller, -50)));
        assertThat(PaymentService.consistent(twiceForOne)).isFalse();
    }
}
