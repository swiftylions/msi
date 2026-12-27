package ir.msi.identity.application;

/** Sends one text message. The caller has already built the whole text. */
public interface SmsSender {

    /** @param phone in the form we store, +989123456789 */
    void send(String phone, String text);

    /**
     * Sends a verification code. Providers with template-based verification may override this method;
     * other providers keep the existing editable-text behavior.
     */
    default void sendVerification(String phone, String code, String renderedText) {
        send(phone, renderedText);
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
