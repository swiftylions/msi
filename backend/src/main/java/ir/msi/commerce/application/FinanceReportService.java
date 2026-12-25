package ir.msi.commerce.application;

import ir.msi.commerce.domain.PurchaseOrder;
import ir.msi.commerce.domain.PurchaseOrder.Status;
import ir.msi.commerce.infrastructure.PurchaseOrderRepository;
import ir.msi.education.application.CourseService;
import ir.msi.identity.application.UserAdministrationService;
import ir.msi.paymentfinance.application.FinanceReports;
import ir.msi.paymentfinance.application.FinanceReports.Day;
import ir.msi.paymentfinance.application.FinanceReports.Liability;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The owner's finance panel: money numbers from the ledger, with course titles and phone numbers put on. */
@Service
@Transactional(readOnly = true)
public class FinanceReportService {

    public static final int MAX_DAYS = 800;
    private static final ZoneId TEHRAN = ZoneId.of("Asia/Tehran");

    public record OrderRow(UUID orderId, Instant paidAt, String courseTitle, String buyerPhone, String sellerPhone,
            long amountRial, long sellerShareRial, long platformShareRial, boolean refunded) {
    }

    public record RefundRow(UUID orderId, Instant createdAt, String courseTitle, String buyerPhone, long amountRial) {
    }

    public record SellerRow(UUID accountId, String phone, long earnedRial, long heldRial, long requestedRial,
            long paidOutRial, long availableRial) {
    }

    public record LedgerRow(UUID id, Instant createdAt, String type, UUID orderId, String phone, long amountRial) {
    }

    public record WithdrawalRow(UUID id, String phone, long amountRial, String status, String reference,
            Instant createdAt, Instant decidedAt) {
    }

    private final FinanceReports reports;
    private final PurchaseOrderRepository orders;
    private final CourseService courses;
    private final UserAdministrationService accounts;

    FinanceReportService(FinanceReports reports, PurchaseOrderRepository orders, CourseService courses,
            UserAdministrationService accounts) {
        this.reports = reports;
        this.orders = orders;
        this.courses = courses;
        this.accounts = accounts;
    }

    public List<Day> daily(int days) {
        return reports.daily(Math.max(1, Math.min(days, MAX_DAYS)));
    }

    public Liability liability() {
        return reports.liability();
    }

    /** @param status PAID, REFUNDED or null for both */
    public List<OrderRow> orders(String status, LocalDate from, LocalDate to) {
        Collection<Status> statuses = status == null ? List.of(Status.PAID, Status.REFUNDED)
                : List.of(Status.valueOf(oneOf(status, Set.of("PAID", "REFUNDED"))));
        List<PurchaseOrder> rows = orders.sold(statuses, start(from), end(to),
                PageRequest.of(0, FinanceReports.MAX_ROWS));
        var phones = phones(rows.stream().flatMap(o -> Stream.of(o.getBuyerAccountId(), o.getSellerAccountId())));
        return rows.stream()
                .map(o -> new OrderRow(o.getId(), o.getPaidAt(), title(o.getCourseId()),
                        phones.get(o.getBuyerAccountId()), phones.get(o.getSellerAccountId()), o.getAmountRial(),
                        o.getSellerShareRial(), o.getPlatformShareRial(), o.getStatus() == Status.REFUNDED))
                .toList();
    }

    public List<RefundRow> refunds(LocalDate from, LocalDate to) {
        var rows = reports.refunds(from, to);
        Map<UUID, PurchaseOrder> byId = orders.findAllById(rows.stream().map(FinanceReports.RefundRow::orderId).toList())
                .stream().collect(java.util.stream.Collectors.toMap(PurchaseOrder::getId, o -> o));
        var phones = phones(byId.values().stream().map(PurchaseOrder::getBuyerAccountId));
        return rows.stream().map(r -> {
            PurchaseOrder order = byId.get(r.orderId());
            return new RefundRow(r.orderId(), r.createdAt(), order == null ? "—" : title(order.getCourseId()),
                    order == null ? null : phones.get(order.getBuyerAccountId()), r.amountRial());
        }).toList();
    }

    public List<SellerRow> sellers() {
        var rows = reports.sellers();
        var phones = phones(rows.stream().map(FinanceReports.SellerBalance::accountId));
        return rows.stream()
                .map(s -> new SellerRow(s.accountId(), phones.get(s.accountId()), s.earnedRial(), s.heldRial(),
                        s.requestedRial(), s.paidOutRial(), s.availableRial()))
                .toList();
    }

    public List<LedgerRow> ledger(String type, LocalDate from, LocalDate to) {
        var rows = reports.ledger(type == null ? null : oneOf(type, ENTRY_TYPES), from, to);
        var phones = phones(rows.stream().map(FinanceReports.LedgerRow::accountId));
        return rows.stream()
                .map(r -> new LedgerRow(r.id(), r.createdAt(), r.type(), r.orderId(),
                        r.accountId() == null ? null : phones.get(r.accountId()), r.amountRial()))
                .toList();
    }

    public List<WithdrawalRow> withdrawals(String status, LocalDate from, LocalDate to) {
        var rows = reports.withdrawals(status == null ? null : oneOf(status, Set.of("REQUESTED", "PAID", "REJECTED")),
                from, to);
        var phones = phones(rows.stream().map(FinanceReports.WithdrawalRow::accountId));
        return rows.stream()
                .map(w -> new WithdrawalRow(w.id(), phones.get(w.accountId()), w.amountRial(), w.status(),
                        w.reference(), w.createdAt(), w.decidedAt()))
                .toList();
    }

    private static final Set<String> ENTRY_TYPES = java.util.Arrays.stream(
            ir.msi.paymentfinance.domain.LedgerEntry.Type.values()).map(Enum::name).collect(java.util.stream.Collectors.toSet());

    /** The one allowed value that is spelled like the text; anything else is a bad request. */
    private static String oneOf(String text, Set<String> allowed) {
        return allowed.stream().filter(v -> v.equals(text)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown value"));
    }

    private static Instant start(LocalDate from) {
        return from == null ? Instant.EPOCH : from.atStartOfDay(TEHRAN).toInstant();
    }

    private static Instant end(LocalDate to) {
        return to == null ? Instant.parse("9999-01-01T00:00:00Z") : to.plusDays(1).atStartOfDay(TEHRAN).toInstant();
    }

    private Map<UUID, String> phones(Stream<UUID> ids) {
        return accounts.phones(ids.filter(java.util.Objects::nonNull).distinct().toList());
    }

    private String title(UUID courseId) {
        return courses.find(courseId).map(c -> c.details().title()).orElse("—");
    }
}
