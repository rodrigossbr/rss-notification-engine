package br.com.rss.notificationengine.core.exception;

public class ProviderReadOnlyException extends RuntimeException {

    public ProviderReadOnlyException(String message) {
        super(message);
    }
}
