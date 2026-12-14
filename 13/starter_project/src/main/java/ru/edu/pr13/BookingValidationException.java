package ru.edu.pr13;

/**
 * Контролируемая ошибка предметных правил.
 *
 * Причина передаётся кодом ({@link Reason}), чтобы вызывающий код и проверки
 * не разбирали текст сообщения. Это и есть предсказуемая обработка
 * ошибочных входных данных: любое нарушение правила даёт один тип исключения
 * с известным кодом.
 */
public class BookingValidationException extends RuntimeException {

    public enum Reason {
        EMPTY_VALUE,
        END_NOT_AFTER_START,
        DURATION_TOO_SHORT,
        DURATION_TOO_LONG,
        START_IN_THE_PAST,
        ROOM_BUSY,
        DUPLICATE_ID,
        NOT_FOUND
    }

    private final Reason reason;

    public BookingValidationException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public BookingValidationException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
