package ir.msi.paymentfinance.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Wallets, seller earnings and withdrawals. Plain SQL: it is mostly sums. */
@Repository
public class MoneyStore {

    public record Earning(UUID orderId, UUID sellerId, long amountRial, Instant availableAt, boolean reversed) {
    }

    public record WalletRow(String kind, long amountRial, Instant createdAt) {
    }

    /** Bank details stay encrypted here. */
    public record Withdrawal(UUID id, UUID accountId, long amountRial, String status, String ibanEnc,
            String holderEnc, String reference, Instant createdAt) {
    }

    public record BankAccount(String ibanEnc, String ibanLast4, String holderEnc) {
    }

    public record Limit(Long minRial, Long maxRial) {
    }

    private final JdbcClient jdbc;

    MoneyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Held to the end of the transaction: one money decision per account at a time. */
    public void lock(UUID accountId) {
        jdbc.sql("SELECT count(*) FROM pg_advisory_xact_lock(hashtextextended(?, 0))")
                .param("money:" + accountId).query(Long.class).single();
    }

    public void addEarning(UUID orderId, UUID sellerId, long amountRial, Instant availableAt) {
        jdbc.sql("""
                INSERT INTO payment_finance.seller_earning
                    (order_id, seller_account_id, amount_rial, available_at, created_at)
                VALUES (?, ?, ?, ?, now())""")
                .params(orderId, sellerId, amountRial, Timestamp.from(availableAt)).update();
    }

    public void reverseEarning(UUID orderId) {
        jdbc.sql("UPDATE payment_finance.seller_earning SET reversed_at = now() "
                + "WHERE order_id = ? AND reversed_at IS NULL").param(orderId).update();
    }

    /** Everyone a sale still owes, in a fixed order so that two refunds never lock accounts the other way round. */
    public List<UUID> sellersOf(UUID orderId) {
        return jdbc.sql("SELECT seller_account_id FROM payment_finance.seller_earning WHERE order_id = ? "
                + "AND reversed_at IS NULL ORDER BY seller_account_id").param(orderId).query(UUID.class).list();
    }

    public List<Earning> earnings(UUID sellerId) {
        return jdbc.sql(EARNING + "WHERE seller_account_id = ? ORDER BY created_at DESC LIMIT 100")
                .param(sellerId).query(MoneyStore::earning).list();
    }

    public List<Earning> heldEarnings() {
        return jdbc.sql(EARNING + "WHERE reversed_at IS NULL AND available_at > now()")
                .query(MoneyStore::earning).list();
    }

    public long held(UUID sellerId) {
        return sum("SELECT coalesce(sum(amount_rial), 0) FROM payment_finance.seller_earning "
                + "WHERE seller_account_id = ? AND reversed_at IS NULL AND available_at > now()", sellerId);
    }

    /** Released earnings less what was withdrawn or asked for; negative after a late refund. */
    public long available(UUID sellerId) {
        return sum("SELECT coalesce(sum(amount_rial), 0) FROM payment_finance.seller_earning "
                        + "WHERE seller_account_id = ? AND reversed_at IS NULL AND available_at <= now()", sellerId)
                - sum("SELECT coalesce(sum(amount_rial), 0) FROM payment_finance.withdrawal "
                        + "WHERE account_id = ? AND status <> 'REJECTED'", sellerId);
    }

    public long deposit(UUID accountId) {
        return sum("SELECT coalesce(sum(amount_rial), 0) FROM payment_finance.wallet_entry WHERE account_id = ?",
                accountId);
    }

    public void addWalletEntry(UUID id, UUID accountId, UUID orderId, String kind, long amountRial, String key) {
        jdbc.sql("""
                INSERT INTO payment_finance.wallet_entry
                    (id, account_id, order_id, kind, amount_rial, idempotency_key, created_at)
                VALUES (?, ?, ?, ?, ?, ?, now())""")
                .params(id, accountId, orderId, kind, amountRial, key).update();
    }

    public void addTopup(UUID id, UUID accountId, long amountRial) {
        jdbc.sql("INSERT INTO payment_finance.wallet_topup (id, account_id, amount_rial, created_at) "
                + "VALUES (?, ?, ?, now())").params(id, accountId, amountRial).update();
    }

    /** The account a topup (or a payment attempt's "order") belongs to, if it is a topup. */
    public Optional<UUID> topupAccount(UUID topupId) {
        return jdbc.sql("SELECT account_id FROM payment_finance.wallet_topup WHERE id = ?")
                .param(topupId).query(UUID.class).optional();
    }

    public Optional<Long> topupAmount(UUID topupId) {
        return jdbc.sql("SELECT amount_rial FROM payment_finance.wallet_topup WHERE id = ?")
                .param(topupId).query(Long.class).optional();
    }

    public boolean hasWalletEntry(String key) {
        return jdbc.sql("SELECT count(*) FROM payment_finance.wallet_entry WHERE idempotency_key = ?")
                .param(key).query(Long.class).single() > 0;
    }

    public List<WalletRow> walletRows(UUID accountId) {
        return jdbc.sql("SELECT kind, amount_rial, created_at FROM payment_finance.wallet_entry "
                        + "WHERE account_id = ? ORDER BY created_at DESC LIMIT 100")
                .param(accountId)
                .query((rs, n) -> new WalletRow(rs.getString(1), rs.getLong(2), rs.getTimestamp(3).toInstant()))
                .list();
    }

    public Optional<BankAccount> bankAccount(UUID accountId) {
        return jdbc.sql("SELECT iban_enc, iban_last4, holder_enc FROM payment_finance.bank_account WHERE account_id = ?")
                .param(accountId)
                .query((rs, n) -> new BankAccount(rs.getString(1), rs.getString(2), rs.getString(3)))
                .optional();
    }

    public void saveBankAccount(UUID accountId, BankAccount bank) {
        jdbc.sql("""
                INSERT INTO payment_finance.bank_account (account_id, iban_enc, iban_last4, holder_enc, updated_at)
                VALUES (?, ?, ?, ?, now())
                ON CONFLICT (account_id) DO UPDATE SET iban_enc = excluded.iban_enc,
                    iban_last4 = excluded.iban_last4, holder_enc = excluded.holder_enc, updated_at = now()""")
                .params(accountId, bank.ibanEnc(), bank.ibanLast4(), bank.holderEnc()).update();
    }

    public Optional<Withdrawal> withdrawalByRequest(UUID accountId, UUID requestId) {
        return jdbc.sql(WITHDRAWAL + "WHERE account_id = ? AND request_id = ?")
                .params(accountId, requestId).query(MoneyStore::withdrawal).optional();
    }

    public Optional<Withdrawal> withdrawal(UUID id) {
        return jdbc.sql(WITHDRAWAL + "WHERE id = ?").param(id).query(MoneyStore::withdrawal).optional();
    }

    public List<Withdrawal> withdrawals(UUID accountId) {
        return jdbc.sql(WITHDRAWAL + "WHERE account_id = ? ORDER BY created_at DESC LIMIT 100")
                .param(accountId).query(MoneyStore::withdrawal).list();
    }

    /** Every request still waiting, newest first; no cap, because a refund must see all of them. */
    public List<Withdrawal> requestedWithdrawals(UUID accountId) {
        return jdbc.sql(WITHDRAWAL + "WHERE account_id = ? AND status = 'REQUESTED' ORDER BY created_at DESC")
                .param(accountId).query(MoneyStore::withdrawal).list();
    }

    public List<Withdrawal> openWithdrawals() {
        return jdbc.sql(WITHDRAWAL + "WHERE status = 'REQUESTED' ORDER BY created_at LIMIT 200")
                .query(MoneyStore::withdrawal).list();
    }

    public void addWithdrawal(UUID id, UUID accountId, UUID requestId, long amountRial, BankAccount bank) {
        jdbc.sql("""
                INSERT INTO payment_finance.withdrawal
                    (id, account_id, request_id, amount_rial, status, iban_enc, holder_enc, created_at)
                VALUES (?, ?, ?, ?, 'REQUESTED', ?, ?, now())""")
                .params(id, accountId, requestId, amountRial, bank.ibanEnc(), bank.holderEnc()).update();
    }

    /** @return false if it was already decided */
    public boolean decide(UUID id, String status, String reference, UUID staffId) {
        return jdbc.sql("UPDATE payment_finance.withdrawal SET status = ?, reference = ?, decided_by = ?, "
                        + "decided_at = now() WHERE id = ? AND status = 'REQUESTED'")
                .params(status, reference, staffId, id).update() == 1;
    }

    public Limit limit() {
        return jdbc.sql("SELECT min_rial, max_rial FROM payment_finance.withdrawal_limit "
                        + "ORDER BY created_at DESC LIMIT 1")
                .query((rs, n) -> new Limit(rs.getObject(1, Long.class), rs.getObject(2, Long.class)))
                .optional()
                .orElse(new Limit(null, null));
    }

    public void addLimit(UUID id, Limit limit, UUID staffId) {
        jdbc.sql("INSERT INTO payment_finance.withdrawal_limit (id, min_rial, max_rial, created_by, created_at) "
                        + "VALUES (?, ?, ?, ?, now())")
                .params(id, limit.minRial(), limit.maxRial(), staffId).update();
    }

    private long sum(String sql, UUID id) {
        return jdbc.sql(sql).param(id).query(Long.class).single();
    }

    private static final String EARNING =
            "SELECT order_id, seller_account_id, amount_rial, available_at, reversed_at "
                    + "FROM payment_finance.seller_earning ";
    private static final String WITHDRAWAL =
            "SELECT id, account_id, amount_rial, status, iban_enc, holder_enc, reference, created_at "
                    + "FROM payment_finance.withdrawal ";

    private static Earning earning(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new Earning(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getLong(3),
                rs.getTimestamp(4).toInstant(), rs.getTimestamp(5) != null);
    }

    private static Withdrawal withdrawal(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new Withdrawal(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getLong(3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7), rs.getTimestamp(8).toInstant());
    }
}
