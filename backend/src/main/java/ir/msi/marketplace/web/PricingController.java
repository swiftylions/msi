package ir.msi.marketplace.web;

import ir.msi.identity.AccountPrincipal;
import ir.msi.marketplace.application.PricingService;
import ir.msi.marketplace.application.PricingService.CoursePricing;
import ir.msi.marketplace.application.PricingService.Settings;
import ir.msi.marketplace.domain.Quote;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class PricingController {

    record Price(@NotNull @Min(1) @Max(Quote.MAX_BASE_RIAL) Long basePriceRial) {
    }

    record Percentages(@NotNull @Min(0) @Max(10_000) Integer commissionBps,
            @NotNull @Min(-9_999) @Max(100_000) Integer adjustmentBps) {
    }

    /** @param settings null until the site owner sets them */
    record Accounting(Settings settings) {
    }

    private final PricingService pricing;

    PricingController(PricingService pricing) {
        this.pricing = pricing;
    }

    /** Lets a publisher see the buyer's price while typing. 409 until the percentages are set. */
    @GetMapping("/api/pricing/quote")
    Quote quote(@RequestParam long basePriceRial) {
        if (basePriceRial < 1 || basePriceRial > Quote.MAX_BASE_RIAL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return pricing.quote(basePriceRial)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "percentages not set"));
    }

    @GetMapping("/api/courses/{id}/price")
    CoursePricing price(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return pricing.ownedPricing(me.accountId(), id);
    }

    @PutMapping("/api/courses/{id}/price")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setPrice(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id, @Valid @RequestBody Price body) {
        pricing.setPrice(me.accountId(), id, body.basePriceRial());
    }

    @GetMapping("/api/admin/pricing")
    Accounting settings() {
        return new Accounting(pricing.settings().orElse(null));
    }

    /** OWNER only; see SecurityConfig. */
    @PutMapping("/api/admin/pricing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeSettings(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody Percentages body) {
        pricing.changeSettings(me.accountId(), new Settings(body.commissionBps(), body.adjustmentBps()));
    }
}
