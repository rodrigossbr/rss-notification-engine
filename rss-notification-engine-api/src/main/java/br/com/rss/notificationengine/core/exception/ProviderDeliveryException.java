package br.com.rss.notificationengine.core.exception;

import lombok.Getter;

@Getter
public class ProviderDeliveryException extends RuntimeException {

    private final String providerCode;
    private final boolean retryable;

    public ProviderDeliveryException(String providerCode, String message, boolean retryable) {
        super(message);
        this.providerCode = providerCode;
        this.retryable = retryable;
    }

    public ProviderDeliveryException(String providerCode, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.providerCode = providerCode;
        this.retryable = retryable;
    }
}
