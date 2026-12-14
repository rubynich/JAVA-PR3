package ru.edu.pr13;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Проверка корректности временного интервала по правилам работы.
 *
 * Проверяются три вещи и только они:
 * 1) длительность не меньше минимума политики;
 * 2) длительность не больше максимума политики;
 * 3) начало не раньше переданного clockNow.
 *
 * Проверка «окончание строго позже начала» является инвариантом
 * {@link TimeSlot} и здесь повторно не дублируется — конструктор уже
 * не даст создать перевёрнутый интервал.
 */
public final class BookingValidator {

    private final BookingPolicy policy;

    public BookingValidator(BookingPolicy policy) {
        if (policy == null) {
            throw new IllegalArgumentException("Политика бронирования не задана");
        }
        this.policy = policy;
    }

    public BookingPolicy policy() {
        return policy;
    }

    public void validate(TimeSlot slot, LocalDateTime clockNow) {
        if (slot == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Интервал бронирования не задан");
        }
        if (clockNow == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Опорное время clockNow не задано");
        }

        Duration duration = slot.duration();
        if (duration.compareTo(policy.minDuration()) < 0) {
            throw new BookingValidationException(BookingValidationException.Reason.DURATION_TOO_SHORT,
                "Бронирование короче %d минут: %d мин".formatted(
                    policy.minDuration().toMinutes(), duration.toMinutes()));
        }
        if (duration.compareTo(policy.maxDuration()) > 0) {
            throw new BookingValidationException(BookingValidationException.Reason.DURATION_TOO_LONG,
                "Бронирование длиннее %d часов: %d мин".formatted(
                    policy.maxDuration().toHours(), duration.toMinutes()));
        }
        if (slot.startsBefore(clockNow)) {
            throw new BookingValidationException(BookingValidationException.Reason.START_IN_THE_PAST,
                "Начало %s раньше опорного времени %s".formatted(slot.start(), clockNow));
        }
    }
}
