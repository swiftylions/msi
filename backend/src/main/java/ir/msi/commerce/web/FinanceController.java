package ir.msi.commerce.web;

import ir.msi.commerce.application.RefundService;
import ir.msi.commerce.application.RefundService.PayoutRow;
import ir.msi.commerce.application.RefundService.ReviewRow;
import ir.msi.commerce.application.RefundService.SaleRow;
import ir.msi.identity.AccountPrincipal;
import ir.msi.paymentfinance.application.WalletService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The site owner's money desk. SecurityConfig lets only OWNER in. */
@RestController
@RequestMapping("/api/admin/finance")
class FinanceController {

    record Note(@NotBlank @Size(max = 200) String text) {
    }

    record Limits(Long minRial, Long maxRial) {
    }

    private final RefundService finance;
    private final WalletService wallets;

    FinanceController(RefundService finance, WalletService wallets) {
        this.finance = finance;
        this.wallets = wallets;
    }

    @GetMapping("/sales")
    List<SaleRow> sales() {
        return finance.sales();
    }

    /** The order's rows in the ledger, and whether they add up. */
    @GetMapping("/sales/{orderId}/ledger")
    ir.msi.paymentfinance.application.PaymentService.Trail ledger(@PathVariable UUID orderId) {
        return finance.trail(orderId);
    }

    @PostMapping("/sales/{orderId}/refund")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void refund(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID orderId) {
        finance.refund(me.accountId(), orderId);
    }

    @GetMapping("/review")
    List<ReviewRow> review() {
        return finance.review();
    }

    @PostMapping("/review/{attemptId}/return")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void returnPayment(@PathVariable UUID attemptId) {
        finance.returnPayment(attemptId);
    }

    @GetMapping("/payouts")
    List<PayoutRow> payouts() {
        return finance.payouts();
    }

    @PostMapping("/payouts/{id}/paid")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void paid(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Note reference) {
        wallets.markPaid(me.accountId(), id, reference.text());
    }

    @PostMapping("/payouts/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Note reason) {
        wallets.reject(me.accountId(), id, reason.text());
    }

    @GetMapping("/limits")
    Object limits() {
        return wallets.limit();
    }

    @PutMapping("/limits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void limits(@AuthenticationPrincipal AccountPrincipal me, @RequestBody Limits limits) {
        wallets.changeLimit(me.accountId(), limits.minRial(), limits.maxRial());
    }
}
