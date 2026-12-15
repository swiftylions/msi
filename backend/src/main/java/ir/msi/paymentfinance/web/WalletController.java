package ir.msi.paymentfinance.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.paymentfinance.application.WalletService;
import ir.msi.paymentfinance.application.WalletService.Payout;
import ir.msi.paymentfinance.application.WalletService.Wallets;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Always the signed-in account's own wallets; no id is taken from the request. */
@RestController
class WalletController {

    /** @param requestId made by the browser once per withdrawal, so a repeated send is harmless */
    record WithdrawRequest(@NotNull UUID requestId, @Positive long amountRial, @Size(max = 40) String iban,
            @Size(max = 100) String holderName) {
    }

    private final WalletService wallets;

    WalletController(WalletService wallets) {
        this.wallets = wallets;
    }

    @GetMapping("/api/wallet")
    Wallets mine(@AuthenticationPrincipal AccountPrincipal me) {
        return wallets.of(me.accountId());
    }

    @PostMapping("/api/wallet/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    Payout withdraw(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody WithdrawRequest request) {
        return wallets.withdraw(me.accountId(), request.requestId(), request.amountRial(), request.iban(),
                request.holderName());
    }
}
