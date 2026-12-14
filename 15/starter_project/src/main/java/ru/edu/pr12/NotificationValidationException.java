package ru.edu.pr12;

/**
 * Контролируемая ошибка конфигурации и выбора канала.
 *
 * Ошибки входных данных возвращаются как {@link NotificationResult} с
 * {@code success = false}, а ошибки настройки (неизвестный канал, null в
 * конструкторе) выбрасываются этим исключением: это дефект сборки
 * приложения, а не пользовательского ввода.
 */
public class NotificationValidationException extends IllegalArgumentException {

    public enum Reason {
        REQUEST_INVALID,
        UNKNOWN_CHANNEL,
        CONFIGURATION_INVALID
    }

    private final Reason reason;

    public NotificationValidationException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
