package ru.edu.pr13;

/**
 * Заявка на бронирование: то, что приходит от пользователя до проверок.
 *
 * Отдельный тип нужен, чтобы сервис не принимал пять параметров подряд
 * и чтобы заявку нельзя было перепутать с уже подтверждённым
 * {@link Booking} (у бронирования есть идентификатор, у заявки — нет).
 */
public record BookingRequest(String room, String employee, TimeSlot slot, String purpose) {

    public BookingRequest {
        room = requireText(room, "Переговорная комната");
        employee = requireText(employee, "Сотрудник");
        if (slot == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Интервал бронирования не задан");
        }
        purpose = purpose == null || purpose.isBlank() ? "-" : purpose.trim();
    }

    public static BookingRequest of(String room, String employee, TimeSlot slot) {
        return new BookingRequest(room, employee, slot, null);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Не заполнено поле: " + field);
        }
        return value.trim();
    }
}
