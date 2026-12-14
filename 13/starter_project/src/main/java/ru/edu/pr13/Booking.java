package ru.edu.pr13;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Подтверждённое бронирование переговорной комнаты.
 *
 * Объект создаётся только после проверок, поэтому все поля уже корректны.
 * Пересечения и буфер проверяет сервис, а не сам объект.
 */
public record Booking(String id, String room, String employee, TimeSlot slot, String purpose) {

    public Booking {
        id = requireText(id, "Идентификатор бронирования");
        room = requireText(room, "Переговорная комната");
        employee = requireText(employee, "Сотрудник");
        if (slot == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Интервал бронирования не задан");
        }
        purpose = purpose == null || purpose.isBlank() ? "-" : purpose.trim();
    }

    public LocalDateTime start() {
        return slot.start();
    }

    public LocalDateTime end() {
        return slot.end();
    }

    public Duration duration() {
        return slot.duration();
    }

    public boolean sameRoom(String otherRoom) {
        return room.equalsIgnoreCase(otherRoom);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Не заполнено поле: " + field);
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return "%s | %s | %s | %s | %s | %d мин"
            .formatted(id, room, employee, slot.describe(), purpose, duration().toMinutes());
    }
}
