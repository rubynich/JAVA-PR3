package ru.edu.pr13;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Полуинтервал времени [start, end) с датой и временем.
 *
 * Класс отвечает только за математику интервалов: длительность,
 * пересечение, конфликт с буфером. Правила политики (15 минут, 8 часов,
 * прошлое) сюда не входят — их проверяет {@link BookingValidator}.
 */
public record TimeSlot(LocalDateTime start, LocalDateTime end) {

    private static final DateTimeFormatter FORMAT =
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public TimeSlot {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Начало и окончание интервала обязательны");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Окончание интервала должно быть строго позже начала");
        }
    }

    public static TimeSlot of(LocalDateTime start, Duration duration) {
        if (duration == null) {
            throw new IllegalArgumentException("Длительность интервала не задана");
        }
        return new TimeSlot(start, start.plus(duration));
    }

    public Duration duration() {
        return Duration.between(start, end);
    }

    /**
     * Пересечение по правилу startA &lt; endB и startB &lt; endA.
     * Интервалы, соприкасающиеся границами (09:00-10:00 и 10:00-11:00),
     * не пересекаются, потому что первое неравенство строгое.
     */
    public boolean overlaps(TimeSlot other) {
        Objects.requireNonNull(other, "Второй интервал не задан");
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    /**
     * Конфликт с учётом буфера: к каждому окончанию добавляется buffer,
     * поэтому соседние бронирования «прилипают» друг к другу.
     * При buffer = 0 правило совпадает с {@link #overlaps(TimeSlot)}.
     */
    public boolean conflictsWith(TimeSlot other, Duration buffer) {
        Objects.requireNonNull(other, "Второй интервал не задан");
        Objects.requireNonNull(buffer, "Буфер не задан");
        if (buffer.isNegative()) {
            throw new IllegalArgumentException("Буфер не может быть отрицательным");
        }
        return start.isBefore(other.end.plus(buffer)) && other.start.isBefore(end.plus(buffer));
    }

    /** Начало раньше переданного момента — для правила «нельзя в прошлое». */
    public boolean startsBefore(LocalDateTime moment) {
        Objects.requireNonNull(moment, "Опорное время не задано");
        return start.isBefore(moment);
    }

    /** Бронирование переходит через полночь, если даты начала и окончания разные. */
    public boolean crossesMidnight() {
        return !start.toLocalDate().equals(end.toLocalDate());
    }

    /** Сдвиг интервала на заданный промежуток — используется в подсказках. */
    public TimeSlot shiftedBy(Duration shift) {
        Objects.requireNonNull(shift, "Сдвиг не задан");
        return new TimeSlot(start.plus(shift), end.plus(shift));
    }

    public String describe() {
        return FORMAT.format(start) + " - " + FORMAT.format(end);
    }
}
