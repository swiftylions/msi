package ir.msi.paymentfinance.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only numbers for the owner's finance panel. Everything is summed from the append-only ledger and the
 * earning, withdrawal and wallet rows, so the panel can never disagree with the books. Days are Tehran days.
 */
@Service
@Transactional(readOnly = true)
public class FinanceReports {

    private static final String TEHRAN = "'Asia/Tehran'";
    public static final int MAX_ROWS = 500;

    /**
     * One day of money. Gross and refunds are what the buyers paid and got back; platform and seller are the parts
     * of those sales after reversals, so {@code platform + seller = gross - refunds}.
     */
    public record Day(LocalDate day, long orders, long grossRial, long refundCount, long refundRial,
            long platformRial, long sellerRial) {
    }

    /** What the site owes: sellers (earned and not yet paid out) and buyers' deposit wallets. */
    public record Liability(long earnedRial, long heldRial, long requestedRial, long paidOutRial, long owedToSellersRial,
            long walletDepositsRial) {
    }

    public record SellerBalance(UUID accountId, long earnedRial, long heldRial, long requestedRial, long paidOutRial,
            long availableRial) {
    }

    public record LedgerRow(UUID id, Instant createdAt, String type, UUID orderId, UUID accountId, long amountRial) {
    }

    public record RefundRow(UUID orderId, Instant createdAt, long amountRial) {
    }

    public record WithdrawalRow(UUID id, UUID accountId, long amountRial, String status, String reference,
            Instant createdAt, Instant decidedAt) {
    }

    private final JdbcClient jdbc;

    FinanceReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Only days with something booked; the screen fills the empty ones. */
    public List<Day> daily(int days) {
        return jdbc.sql("""
                SELECT (created_at AT TIME ZONE %1$s)::date AS d,
                    count(*) FILTER (WHERE entry_type = 'SALE_RECEIPT'),
                    coalesce(sum(amount_rial) FILTER (WHERE entry_type = 'SALE_RECEIPT'), 0),
                    count(*) FILTER (WHERE entry_type = 'RECEIPT_REVERSAL'),
                    coalesce(-sum(amount_rial) FILTER (WHERE entry_type = 'RECEIPT_REVERSAL'), 0),
                    coalesce(sum(amount_rial) FILTER (WHERE entry_type IN ('PLATFORM_FEE', 'FEE_REVERSAL')), 0),
                    coalesce(sum(amount_rial) FILTER (WHERE entry_type IN ('SELLER_OBLIGATION', 'OBLIGATION_REVERSAL')), 0)
                FROM payment_finance.ledger_entry
                WHERE entry_type IN ('SALE_RECEIPT', 'RECEIPT_REVERSAL', 'PLATFORM_FEE', 'FEE_REVERSAL',
                                     'SELLER_OBLIGATION', 'OBLIGATION_REVERSAL')
                  AND (created_at AT TIME ZONE %1$s)::date >= (now() AT TIME ZONE %1$s)::date - ?
                GROUP BY d ORDER BY d""".formatted(TEHRAN))
                .param(days)
                .query((rs, n) -> new Day(rs.getObject(1, LocalDate.class), rs.getLong(2), rs.getLong(3), rs.getLong(4),
                        rs.getLong(5), rs.getLong(6), rs.getLong(7)))
                .list();
    }

    public Liability liability() {
        return jdbc.sql("""
                SELECT e.earned, e.held, w.requested, w.paid, e.earned - w.paid, d.deposits FROM
                    (SELECT coalesce(sum(amount_rial) FILTER (WHERE reversed_at IS NULL), 0) AS earned,
                            coalesce(sum(amount_rial) FILTER (WHERE reversed_at IS NULL AND available_at > now()), 0) AS held
                     FROM payment_finance.seller_earning) e,
                    (SELECT coalesce(sum(amount_rial) FILTER (WHERE status = 'REQUESTED'), 0) AS requested,
                            coalesce(sum(amount_rial) FILTER (WHERE status = 'PAID'), 0) AS paid
                     FROM payment_finance.withdrawal) w,
                    (SELECT coalesce(sum(amount_rial), 0) AS deposits FROM payment_finance.wallet_entry) d""")
                .query((rs, n) -> new Liability(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4),
                        rs.getLong(5), rs.getLong(6)))
                .single();
    }

    public List<SellerBalance> sellers() {
        return jdbc.sql("""
                SELECT coalesce(e.id, w.id), coalesce(e.earned, 0), coalesce(e.held, 0), coalesce(w.requested, 0),
                       coalesce(w.paid, 0)
                FROM (SELECT seller_account_id AS id,
                             sum(amount_rial) FILTER (WHERE reversed_at IS NULL) AS earned,
                             sum(amount_rial) FILTER (WHERE reversed_at IS NULL AND available_at > now()) AS held
                      FROM payment_finance.seller_earning GROUP BY seller_account_id) e
                FULL JOIN (SELECT account_id AS id,
                                  sum(amount_rial) FILTER (WHERE status = 'REQUESTED') AS requested,
                                  sum(amount_rial) FILTER (WHERE status = 'PAID') AS paid
                           FROM payment_finance.withdrawal GROUP BY account_id) w ON e.id = w.id
                ORDER BY coalesce(e.earned, 0) DESC, coalesce(e.id, w.id)
                LIMIT %d""".formatted(MAX_ROWS))
                .query((rs, n) -> {
                    long earned = rs.getLong(2);
                    long held = rs.getLong(3);
                    long requested = rs.getLong(4);
                    long paid = rs.getLong(5);
                    return new SellerBalance(rs.getObject(1, UUID.class), earned, held, requested, paid,
                            earned - held - requested - paid);
                })
                .list();
    }

    /** @param type a ledger entry type, or null for all */
    public List<LedgerRow> ledger(String type, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT id, created_at, entry_type, order_id, account_id, amount_rial
                FROM payment_finance.ledger_entry
                WHERE (?::text IS NULL OR entry_type = ?)
                  AND (?::date IS NULL OR (created_at AT TIME ZONE %1$s)::date >= ?)
                  AND (?::date IS NULL OR (created_at AT TIME ZONE %1$s)::date <= ?)
                ORDER BY created_at DESC, id DESC LIMIT %2$d""".formatted(TEHRAN, MAX_ROWS))
                .params(type, type, from, from, to, to)
                .query((rs, n) -> new LedgerRow(rs.getObject(1, UUID.class), rs.getTimestamp(2).toInstant(),
                        rs.getString(3), rs.getObject(4, UUID.class), rs.getObject(5, UUID.class), rs.getLong(6)))
                .list();
    }

    public List<RefundRow> refunds(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT order_id, created_at, -amount_rial FROM payment_finance.ledger_entry
                WHERE entry_type = 'RECEIPT_REVERSAL'
                  AND (?::date IS NULL OR (created_at AT TIME ZONE %1$s)::date >= ?)
                  AND (?::date IS NULL OR (created_at AT TIME ZONE %1$s)::date <= ?)
                ORDER BY created_at DESC, id DESC LIMIT %2$d""".formatted(TEHRAN, MAX_ROWS))
                .params(from, from, to, to)
                .query((rs, n) -> new RefundRow(rs.getObject(1, UUID.class), rs.getTimestamp(2).toInstant(),
                        rs.getLong(3)))
                .list();
    }

    /** History of withdrawals without any bank detail. @param status REQUESTED, PAID, REJECTED or null for all */
    public List<WithdrawalRow> withdrawals(String status, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT id, account_id, amount_rial, status, reference, created_at, decided_at
                FROM payment_finance.withdrawal
                WHERE (?::text IS NULL OR status = ?)
                  AND (?::date IS NULL OR (created_at AT TIME ZONE %1$s)::date >= ?)
                  AND (?::date IS NULL OR (created_at AT TIME ZONE %1$s)::date <= ?)
                ORDER BY created_at DESC, id DESC LIMIT %2$d""".formatted(TEHRAN, MAX_ROWS))
                .params(status, status, from, from, to, to)
                .query((rs, n) -> new WithdrawalRow(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                        rs.getLong(3), rs.getString(4), rs.getString(5), rs.getTimestamp(6).toInstant(),
                        rs.getTimestamp(7) == null ? null : rs.getTimestamp(7).toInstant()))
                .list();
    }
}
