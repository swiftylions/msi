package ir.msi.commerce.web;

import ir.msi.commerce.application.CheckoutService;
import ir.msi.commerce.application.CheckoutService.OrderView;
import ir.msi.commerce.application.CheckoutService.Started;
import ir.msi.identity.AccountPrincipal;
import ir.msi.paymentfinance.application.TopupService;
import java.net.URI;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CheckoutController {

    private final CheckoutService checkout;
    private final TopupService topups;
    private final String publicUrl;

    CheckoutController(CheckoutService checkout, TopupService topups, @Value("${msi.payment.public-url}") String publicUrl) {
        this.checkout = checkout;
        this.topups = topups;
        this.publicUrl = publicUrl;
    }

    @PostMapping("/api/courses/{id}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    Started buy(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return checkout.buy(me.accountId(), id);
    }

    @PostMapping("/api/courses/{id}/wallet-purchase")
    @ResponseStatus(HttpStatus.CREATED)
    OrderView buyWithWallet(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return checkout.buyWithWallet(me.accountId(), id);
    }

    @GetMapping("/api/orders/{id}")
    OrderView order(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return checkout.view(me.accountId(), id);
    }

    @PostMapping("/api/orders/{id}/check")
    OrderView check(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return checkout.check(me.accountId(), id);
    }

    /**
     * Where the bank posts the buyer back, with SEP's field names. Open to anyone and without CSRF, because it comes
     * from another site; see {@link CheckoutService#returned}.
     */
    @PostMapping(path = "/api/payments/saman/callback", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<Void> callback(@RequestParam(name = "ResNum", defaultValue = "") String resNum,
            @RequestParam(name = "State", defaultValue = "") String state,
            @RequestParam(name = "RefNum", required = false) String refNum,
            @RequestParam(name = "TraceNo", required = false) String traceNo) {
        UUID attemptId = uuid(resNum);
        if (attemptId != null && topups.owns(attemptId)) {
            topups.returned(attemptId, state, refNum, traceNo);
            return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(publicUrl + "/account/wallet"))
                    .build();
        }
        String next = attemptId == null ? "/" : checkout.returned(attemptId, state, refNum, traceNo)
                .map(id -> "/checkout/orders/" + id)
                .orElse("/");
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(publicUrl + next)).build();
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
