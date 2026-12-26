package ir.msi.commerce.web;

import ir.msi.commerce.application.FinanceReportService;
import ir.msi.commerce.application.FinanceReportService.LedgerRow;
import ir.msi.commerce.application.FinanceReportService.OrderRow;
import ir.msi.commerce.application.FinanceReportService.RefundRow;
import ir.msi.commerce.application.FinanceReportService.SellerRow;
import ir.msi.commerce.application.FinanceReportService.WithdrawalRow;
import ir.msi.paymentfinance.application.FinanceReports.Day;
import ir.msi.paymentfinance.application.FinanceReports.Liability;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only finance reports. SecurityConfig lets only OWNER into /api/admin/finance. */
@RestController
@RequestMapping("/api/admin/finance/reports")
class FinanceReportController {

    private final FinanceReportService reports;

    FinanceReportController(FinanceReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/daily")
    List<Day> daily(@RequestParam(defaultValue = "800") int days) {
        return reports.daily(days);
    }

    @GetMapping("/liability")
    Liability liability() {
        return reports.liability();
    }

    @GetMapping("/orders")
    List<OrderRow> orders(@RequestParam(required = false) String status, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.orders(status, from, to);
    }

    @GetMapping("/refunds")
    List<RefundRow> refunds(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.refunds(from, to);
    }

    @GetMapping("/sellers")
    List<SellerRow> sellers() {
        return reports.sellers();
    }

    @GetMapping("/ledger")
    List<LedgerRow> ledger(@RequestParam(required = false) String type, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.ledger(type, from, to);
    }

    @GetMapping("/withdrawals")
    List<WithdrawalRow> withdrawals(@RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.withdrawals(status, from, to);
    }
}
