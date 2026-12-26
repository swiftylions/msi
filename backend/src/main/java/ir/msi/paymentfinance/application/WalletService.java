package ir.msi.paymentfinance.application;

import ir.msi.paymentfinance.domain.LedgerEntry;
import ir.msi.paymentfinance.infrastructure.LedgerEntryRepository;
import ir.msi.paymentfinance.infrastructure.MoneyStore;
import ir.msi.paymentfinance.infrastructure.MoneyStore.BankAccount;
import ir.msi.paymentfinance.infrastructure.MoneyStore.Earning;
import ir.msi.paymentfinance.infrastructure.MoneyStore.Limit;
import ir.msi.paymentfinance.infrastructure.MoneyStore.WalletRow;
import ir.msi.paymentfinance.infrastructure.MoneyStore.Withdrawal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.security.crypto.encrypt.TextEncryptor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The two wallets. Deposit: refunds, spent only on courses. Income: a seller's released earnings, paid out to their
 * bank. Every limit is checked here against rows in the database; nothing the browser says about a balance is used.
 */
@Service
@Transactional
public class WalletService {

    public record Income(UUID orderId, long amountRial, Instant availableAt, String state) {
    }

    public record Payout(UUID id, long amountRial, String status, String reference, Instant createdAt) {
    }

    public record Wallets(long depositRial, long availableRial, long heldRial, Long minRial, Long maxRial,
            boolean withdrawalsOn, String ibanLast4, List<Income> earnings, List<Payout> withdrawals,
            List<WalletRow> deposits, long topupMaxRial) {
    }

    /** For the site owner, who pays it by hand. */
    public record OpenPayout(UUID id, UUID accountId, long amountRial, String iban, String holderName,
            Instant createdAt) {
    }

    private final MoneyStore money;
    private final LedgerEntryRepository ledger;
    private final Duration hold;
    private final TextEncryptor encryptor;
    private final long topupMax;

    WalletService(MoneyStore money, LedgerEntryRepository ledger, @Value("${msi.earnings.hold}") Duration hold,
            @Value("${msi.payout.data-key}") String dataKey, @Value("${msi.topup.max-rial}") long topupMax) {
        this.topupMax = topupMax;
        this.money = money;
        this.ledger = ledger;
        this.hold = hold;
        // Without a key there is nowhere safe to put a bank number, so withdrawals stay off.
        this.encryptor = dataKey.isBlank() ? null : Encryptors.delux(dataKey, "6d73692d62616e6b");
    }

    @Transactional(readOnly = true)
    public Wallets of(UUID accountId) {
        Instant now = Instant.now();
        Limit limit = money.limit();
        return new Wallets(money.deposit(accountId), money.available(accountId), money.held(accountId),
                limit.minRial(), limit.maxRial(), encryptor != null,
                money.bankAccount(accountId).map(BankAccount::ibanLast4).orElse(null),
                money.earnings(accountId).stream()
                        .map(e -> new Income(e.orderId(), e.amountRial(), e.availableAt(),
                                e.reversed() ? "REVERSED" : e.availableAt().isAfter(now) ? "HELD" : "AVAILABLE"))
                        .toList(),
                money.withdrawals(accountId).stream().map(WalletService::payout).toList(),
                money.walletRows(accountId), topupMax);
    }

    // ---- earnings ----

    public void recordEarning(UUID orderId, UUID sellerId, long amountRial) {
        money.addEarning(orderId, sellerId, amountRial, Instant.now().plus(hold));
    }

    /** Takes the sale back from everyone it paid. */
    public void reverseEarnings(UUID orderId) {
        List<UUID> sellers = money.sellersOf(orderId);
        sellers.forEach(money::lock);
        money.reverseEarning(orderId);
        for (UUID sellerId : sellers) {
            // A request the balance no longer covers must not stay on the owner's to-pay list. Newest go first.
            for (Withdrawal withdrawal : money.requestedWithdrawals(sellerId)) {
                if (money.available(sellerId) >= 0) {
                    break;
                }
                money.decide(withdrawal.id(), "REJECTED", "a sale was refunded", null);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Earning> heldEarnings() {
        return money.heldEarnings();
    }

    // ---- deposit wallet ----

    public void spend(UUID accountId, UUID orderId, long amountRial) {
        money.lock(accountId);
        if (amountRial <= 0 || money.deposit(accountId) < amountRial) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "not enough in the wallet");
        }
        money.addWalletEntry(UUID.randomUUID(), accountId, orderId, "PURCHASE", -amountRial, "SPEND:" + orderId);
    }

    public void refund(UUID accountId, UUID orderId, long amountRial) {
        money.addWalletEntry(UUID.randomUUID(), accountId, orderId, "REFUND", amountRial, "REFUND:" + orderId);
    }

    /** A second or late payment, given back. The key makes it happen once. */
    public void returnPayment(UUID accountId, UUID orderId, UUID attemptId, long amountRial) {
        String key = "RETURN:" + attemptId;
        money.lock(accountId);
        if (money.hasWalletEntry(key)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already returned");
        }
        money.addWalletEntry(UUID.randomUUID(), accountId, orderId, "RETURNED_PAYMENT", amountRial, key);
    }

    // ---- withdrawals ----

    public Payout withdraw(UUID accountId, UUID requestId, long amountRial, String iban, String holderName) {
        if (encryptor == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "withdrawals are not switched on");
        }
        money.lock(accountId);
        var repeated = money.withdrawalByRequest(accountId, requestId);
        if (repeated.isPresent()) {
            return payout(repeated.get());
        }
        Limit limit = money.limit();
        if (amountRial <= 0 || amountRial > money.available(accountId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "more than is available");
        }
        if ((limit.minRial() != null && amountRial < limit.minRial())
                || (limit.maxRial() != null && amountRial > limit.maxRial())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "outside the withdrawal limits");
        }
        BankAccount bank = bank(accountId, iban, holderName);
        UUID id = UUID.randomUUID();
        money.addWithdrawal(id, accountId, requestId, amountRial, bank);
        return payout(money.withdrawal(id).orElseThrow());
    }

    /** New details replace the saved ones; blank means use the saved ones. */
    private BankAccount bank(UUID accountId, String iban, String holderName) {
        if (iban == null || iban.isBlank()) {
            return money.bankAccount(accountId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "bank account needed"));
        }
        String clean = iban.replaceAll("\\s", "").toUpperCase();
        if (!validIban(clean) || holderName == null || holderName.isBlank() || holderName.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad bank account");
        }
        BankAccount bank = new BankAccount(encryptor.encrypt(clean), clean.substring(clean.length() - 4),
                encryptor.encrypt(holderName.strip()));
        money.saveBankAccount(accountId, bank);
        return bank;
    }

    /** An Iranian IBAN (شبا): IR and 24 digits, with the standard mod-97 check. */
    static boolean validIban(String iban) {
        if (!iban.matches("IR[0-9]{24}")) {
            return false;
        }
        // I = 18, R = 27.
        String number = iban.substring(4) + "1827" + iban.substring(2, 4);
        return new BigInteger(number).mod(BigInteger.valueOf(97)).intValue() == 1;
    }

    @Transactional(readOnly = true)
    public List<OpenPayout> openPayouts() {
        if (encryptor == null) {
            return List.of();
        }
        return money.openWithdrawals().stream()
                .map(w -> new OpenPayout(w.id(), w.accountId(), w.amountRial(), encryptor.decrypt(w.ibanEnc()),
                        encryptor.decrypt(w.holderEnc()), w.createdAt()))
                .toList();
    }

    /** The transfer itself happens outside the site; this records it. */
    public void markPaid(UUID staffId, UUID withdrawalId, String reference) {
        Withdrawal withdrawal = decide(staffId, withdrawalId, "PAID", reference);
        ledger.save(new LedgerEntry(null, LedgerEntry.Type.PAYOUT, withdrawal.accountId(), withdrawal.amountRial(),
                "PAYOUT:" + withdrawalId));
    }

    /** The money becomes available to the seller again. */
    public void reject(UUID staffId, UUID withdrawalId, String reason) {
        decide(staffId, withdrawalId, "REJECTED", reason);
    }

    private Withdrawal decide(UUID staffId, UUID id, String status, String reference) {
        if (!money.decide(id, status, reference, staffId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "no open withdrawal");
        }
        return money.withdrawal(id).orElseThrow();
    }

    @Transactional(readOnly = true)
    public Limit limit() {
        return money.limit();
    }

    public void changeLimit(UUID staffId, Long minRial, Long maxRial) {
        if ((minRial != null && minRial <= 0) || (maxRial != null && maxRial <= 0)
                || (minRial != null && maxRial != null && minRial > maxRial)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad limits");
        }
        money.addLimit(UUID.randomUUID(), new Limit(minRial, maxRial), staffId);
    }

    private static Payout payout(Withdrawal w) {
        return new Payout(w.id(), w.amountRial(), w.status(), w.reference(), w.createdAt());
    }
}
