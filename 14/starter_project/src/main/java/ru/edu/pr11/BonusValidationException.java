package ru.edu.pr11;

/**
 * Контролируемая ошибка предметных правил расчёта премии.
 *
 * Наследуется от {@link IllegalArgumentException}, поэтому в тестах можно
 * проверять как конкретный тип, так и общий контракт «некорректный аргумент».
 * Код причины позволяет тесту не зависеть от текста сообщения.
 */
public class BonusValidationException extends IllegalArgumentException {

    public enum Reason {
        SALARY_INVALID,
        KPI_INVALID,
        RATING_INVALID,
        YEARS_INVALID,
        EMPTY_VALUE,
        POLICY_INVALID
    }

    private final Reason reason;

    public BonusValidationException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
