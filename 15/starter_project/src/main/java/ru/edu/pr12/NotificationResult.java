package ru.edu.pr12;

/**
 * Результат одной попытки отправки.
 *
 * Детали не влияют на управление: сервис смотрит только на {@link #success()}
 * и при необходимости принимает решение о резервном канале.
 */
public record NotificationResult(boolean success, String details) {

    public NotificationResult {
        if (details == null || details.isBlank()) {
            details = success ? "отправлено" : "отправка не выполнена";
        }
    }

    public static NotificationResult ok(String details) {
        return new NotificationResult(true, details);
    }

    public static NotificationResult fail(String details) {
        return new NotificationResult(false, details);
    }
}
