package ir.msi.identity.application;

/** Sends one text message. The caller has already built the whole text. */
public interface SmsSender {

    /** @param phone in the form we store, +989123456789 */
    void send(String phone, String text);

    /** Sends OTP values separately so template-based providers do not need to parse a rendered message. */
    default void sendVerification(String phone, String code, String domain, String fallbackText) {
        send(phone, fallbackText);
    }

    /** The message could not be sent; nothing was delivered. */
    class SmsException extends RuntimeException {

        public SmsException(String message) {
            super(message);
        }

        public SmsException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
