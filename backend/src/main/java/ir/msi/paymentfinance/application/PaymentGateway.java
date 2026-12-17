package ir.msi.paymentfinance.application;

/**
 * The bank gateway, shaped like Saman's (SEP): ask for a token, send the buyer there, then verify what came back.
 * Amounts are whole Rial.
 */
public interface PaymentGateway {

    /** @param originalAmountRial what the bank says was paid; 0 if it did not say */
    record Verification(boolean success, int resultCode, String description, long originalAmountRial) {
    }

    /** The gateway could not be reached or gave no usable answer, so the outcome is unknown. */
    class GatewayException extends RuntimeException {

        public GatewayException(String message) {
            super(message);
        }

        public GatewayException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    String name();

    /** @param resNum our unique reference, echoed back by the bank */
    String requestToken(long amountRial, String resNum, String redirectUrl, String cellNumber);

    /** Where the buyer's browser goes. */
    String paymentUrl(String token);

    Verification verify(String refNum);

    /**
     * Only the mock bank: pay at once, without any page, and return the bank reference. A real bank has no such
     * thing, so the default is nothing.
     */
    default java.util.Optional<String> payInstantly(String token) {
        return java.util.Optional.empty();
    }
}
