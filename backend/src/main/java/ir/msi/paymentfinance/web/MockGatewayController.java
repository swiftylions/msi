package ir.msi.paymentfinance.web;

import ir.msi.paymentfinance.infrastructure.MockSepGateway;
import ir.msi.paymentfinance.infrastructure.MockSepGateway.Session;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The pretend bank page's backend. Exists only while the mock gateway is switched on. */
@RestController
@RequestMapping("/api/mock-gateway")
@ConditionalOnProperty(name = "msi.payment.gateway", havingValue = "mock")
class MockGatewayController {

    /** @param callback the fields SEP would post back, under its names */
    record Outcome(String redirectUrl, Map<String, String> callback) {
    }

    private final MockSepGateway bank;

    MockGatewayController(MockSepGateway bank) {
        this.bank = bank;
    }

    @GetMapping("/{token}")
    Session session(@PathVariable String token) {
        return bank.session(token).orElseThrow(MockGatewayController::notFound);
    }

    @PostMapping("/{token}/pay")
    Outcome pay(@PathVariable String token) {
        Session session = bank.session(token).orElseThrow(MockGatewayController::notFound);
        String refNum = bank.pay(token).orElseThrow(MockGatewayController::notFound);
        return new Outcome(session.redirectUrl(), Map.of("State", "OK", "Status", "2", "ResNum", session.resNum(),
                "RefNum", refNum, "TraceNo", "000000", "Amount", String.valueOf(session.amountRial())));
    }

    @PostMapping("/{token}/cancel")
    Outcome cancel(@PathVariable String token) {
        Session session = bank.session(token).orElseThrow(MockGatewayController::notFound);
        return new Outcome(session.redirectUrl(),
                Map.of("State", "CanceledByUser", "Status", "1", "ResNum", session.resNum()));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
