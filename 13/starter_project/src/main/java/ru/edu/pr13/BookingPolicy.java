package ru.edu.pr13;

import java.time.Duration;

/**
 * Единственная точка, где хранятся пороги предметной области.
 *
 * Ни один другой класс не должен содержать собственных чисел 15 минут,
 * 8 часов или 35 минут: сценарий спрашивает политику, а политика отвечает.
 * Благодаря этому индивидуальное изменение варианта (буфер) затрагивает
 * ровно один класс.
 */
public final class BookingPolicy {

    /** Номер варианта индивидуальной части. */
    public static final int VARIANT = 6;

    /** Минимальная длительность бронирования по общему правилу работы. */
    public static final Duration MIN_DURATION = Duration.ofMinutes(15);

    /** Максимальная длительность бронирования по общему правилу работы. */
    public static final Duration MAX_DURATION = Duration.ofHours(8);

    /** Вариант 6: обязательный буфер между бронированиями одной комнаты. */
    public static final Duration BUFFER = Duration.ofMinutes(35);

    private final Duration minDuration;
    private final Duration maxDuration;
    private final Duration buffer;

    public BookingPolicy(Duration minDuration, Duration maxDuration, Duration buffer) {
        if (minDuration == null || maxDuration == null || buffer == null) {
            throw new IllegalArgumentException("Пороги политики бронирования не заданы");
        }
        if (minDuration.isZero() || minDuration.isNegative()) {
            throw new IllegalArgumentException("Минимальная длительность должна быть положительной");
        }
        if (maxDuration.compareTo(minDuration) < 0) {
            throw new IllegalArgumentException("Максимальная длительность меньше минимальной");
        }
        if (buffer.isNegative()) {
            throw new IllegalArgumentException("Буфер между бронированиями не может быть отрицательным");
        }
        this.minDuration = minDuration;
        this.maxDuration = maxDuration;
        this.buffer = buffer;
    }

    /** Политика, требуемая заданием: 15 минут, 8 часов, буфер варианта 6. */
    public static BookingPolicy variant6() {
        return new BookingPolicy(MIN_DURATION, MAX_DURATION, BUFFER);
    }

    public Duration minDuration() {
        return minDuration;
    }

    public Duration maxDuration() {
        return maxDuration;
    }

    public Duration buffer() {
        return buffer;
    }

    /** Полная длительность допустима, если попадает в отрезок [min, max]. */
    public boolean isDurationAllowed(Duration duration) {
        return duration != null
            && duration.compareTo(minDuration) >= 0
            && duration.compareTo(maxDuration) <= 0;
    }

    @Override
    public String toString() {
        return "BookingPolicy{min=%s, max=%s, buffer=%s, variant=%d}"
            .formatted(minDuration, maxDuration, buffer, VARIANT);
    }
}
