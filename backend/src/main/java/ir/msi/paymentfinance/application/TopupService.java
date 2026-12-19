package ir.msi.paymentfinance.application;

import ir.msi.paymentfinance.application.PaymentGateway.GatewayException;
import ir.msi.paymentfinance.application.PaymentGateway.Verification;
import ir.msi.paymentfinance.domain.PaymentAttempt;
import ir.msi.paymentfinance.domain.PaymentAttempt.Disposition;
import ir.msi.paymentfinance.domain.PaymentAttempt.State;
import ir.msi.paymentfinance.infrastructure.MoneyStore;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Charging the deposit wallet through the bank. Same rule as a purchase: only the bank's answer to verify, never the
 * browser's return, puts money in. The amount comes from our own row, never from the browser's return.
 */
@Service
public class TopupService {

    /** @param credited true when the mock bank already paid, so there is nowhere to send the buyer */
    public record Started(UUID topupId, String paymentUrl, boolean credited) {
    }

    private static final Logger log = LoggerFactory.getLogger(TopupService.class);
    private static final int ALREADY_VERIFIED = 2;

    private final PaymentService payments;
    private final MoneyStore money;
    private final TransactionTemplate transaction;
    private final String publicUrl;
    private final long maxRial;

    TopupService(PaymentService payments, MoneyStore money, PlatformTransactionManager transactions,
            @Value("${msi.payment.public-url}") String publicUrl, @Value("${msi.topup.max-rial}") long maxRial) {
        this.payments = payments;
        this.money = money;
        this.transaction = new TransactionTemplate(transactions);
        this.publicUrl = publicUrl;
        this.maxRial = maxRial;
    }

    public long maxRial() {
        return maxRial;
    }

    public Started start(UUID accountId, long amountRial, String cellNumber) {
        if (amountRial <= 0 || amountRial > maxRial) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount outside the allowed range");
        }
        PaymentGateway gateway = payments.gateway();
        UUID topupId = UUID.randomUUID();
        PaymentAttempt attempt = transaction.execute(tx -> {
            money.addTopup(topupId, accountId, amountRial);
            return payments.start(topupId, amountRial);
        });
        String token;
        try {
            token = gateway.requestToken(amountRial, attempt.getId().toString(),
                    publicUrl + "/api/payments/saman/callback", cellNumber);
        } catch (GatewayException e) {
            log.warn("token request failed for topup attempt {}", attempt.getId(), e);
            transaction.executeWithoutResult(tx -> attempt(attempt.getId()).initiationFailed(e.getMessage()));
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "the bank did not answer");
        }
        transaction.executeWithoutResult(tx -> attempt(attempt.getId()).redirected(token));
        // The mock bank pays by itself: same verify path as a real return, just no page in between.
        var paid = gateway.payInstantly(token);
        if (paid.isPresent()) {
            returned(attempt.getId(), "OK", paid.get(), "000000");
            return new Started(topupId, null, true);
        }
        return new Started(topupId, gateway.paymentUrl(token), false);
    }

    /** Is this payment attempt a topup? */
    public boolean owns(UUID attemptId) {
        return transaction.execute(tx -> payments.find(attemptId)
                .flatMap(a -> money.topupAccount(a.getOrderId())).isPresent());
    }

    public Optional<UUID> account(UUID topupId) {
        return transaction.execute(tx -> money.topupAccount(topupId));
    }

    /** The browser coming back from the bank: it only says what to ask the bank about. */
    public void returned(UUID attemptId, String state, String refNum, String traceNo) {
        boolean toVerify = Boolean.TRUE.equals(transaction.execute(tx -> {
            PaymentAttempt attempt = attempt(attemptId);
            money.lock(money.topupAccount(attempt.getOrderId()).orElseThrow());
            attempt = attempt(attemptId);
            if (attempt.getState() == State.VERIFIED) {
                return false;
            }
            if (!"OK".equals(state) || refNum == null || refNum.isBlank() || refNum.length() > 100) {
                if (attempt.getState() == State.INITIATED || attempt.getState() == State.REDIRECTED) {
                    attempt.failed(state);
                }
                return false;
            }
            if (payments.refUsedElsewhere(refNum, attemptId)) {
                log.warn("topup attempt {} came back with a bank reference already used", attemptId);
                return false;
            }
            attempt.returned(refNum, traceNo == null || traceNo.length() > 100 ? null : traceNo);
            return true;
        }));
        if (toVerify) {
            verify(attemptId);
        }
    }

    private void verify(UUID attemptId) {
        String refNum = transaction.execute(tx -> attempt(attemptId).getRefNum());
        Verification answer;
        try {
            answer = payments.gateway().verify(refNum);
        } catch (GatewayException e) {
            log.warn("verify failed for topup attempt {}", attemptId, e);
            transaction.executeWithoutResult(tx -> {
                PaymentAttempt attempt = attempt(attemptId);
                if (attempt.getState() != State.VERIFIED) {
                    attempt.unresolved(e.getMessage());
                }
            });
            return;
        }
        transaction.executeWithoutResult(tx -> apply(attemptId, refNum, answer));
    }

    private void apply(UUID attemptId, String refNum, Verification answer) {
        PaymentAttempt attempt = attempt(attemptId);
        UUID accountId = money.topupAccount(attempt.getOrderId()).orElseThrow();
        money.lock(accountId);
        attempt = attempt(attemptId);
        if (attempt.getState() == State.VERIFIED || !refNum.equals(attempt.getRefNum())) {
            return;
        }
        if (!answer.success() && answer.resultCode() == ALREADY_VERIFIED) {
            attempt.unresolved("verified before, amount unknown");
            return;
        }
        if (!answer.success() || (answer.resultCode() != 0 && answer.resultCode() != ALREADY_VERIFIED)) {
            attempt.refused(answer.resultCode() + " " + answer.description());
            return;
        }
        long expected = money.topupAmount(attempt.getOrderId()).orElseThrow();
        if (answer.originalAmountRial() != expected) {
            log.warn("topup attempt {}: the bank's amount differs from ours", attemptId);
            attempt.verified(false, Disposition.UNDECIDED);
            return;
        }
        attempt.verified(true, Disposition.APPLIED);
        // The key makes a second credit for the same topup impossible.
        if (!money.hasWalletEntry("TOPUP:" + attempt.getOrderId())) {
            money.addWalletEntry(UUID.randomUUID(), accountId, attempt.getOrderId(), "TOPUP", expected,
                    "TOPUP:" + attempt.getOrderId());
        }
    }

    private PaymentAttempt attempt(UUID id) {
        return payments.find(id).orElseThrow();
    }
}
