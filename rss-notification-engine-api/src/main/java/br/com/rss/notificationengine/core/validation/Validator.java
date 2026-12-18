package br.com.rss.notificationengine.core.validation;

public interface Validator<T> {

    void validate(T target);
}
