package xyz.wvr.vmrust.iloverust;

public class RustExecutionException extends RuntimeException {
    public RustExecutionException(String message) {
        super(message);
    }

    public RustExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}