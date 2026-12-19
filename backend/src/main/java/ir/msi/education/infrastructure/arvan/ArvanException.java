package ir.msi.education.infrastructure.arvan;

public class ArvanException extends RuntimeException {

    public ArvanException(String message) {
        super(message);
    }

    public ArvanException(String message, Throwable cause) {
        super(message, cause);
    }
}
