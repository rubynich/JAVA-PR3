package ru.edu.pr13;

import java.util.List;

/**
 * Результат «мягкой» загрузки CSV: принятые строки и отказы с причинами.
 *
 * Такой отчёт позволяет показать предсказуемую обработку ошибок:
 * одна испорченная строка не уничтожает весь набор данных.
 */
public record CsvLoadReport(List<Booking> bookings, List<String> errors) {

    public CsvLoadReport {
        bookings = List.copyOf(bookings);
        errors = List.copyOf(errors);
    }

    public int accepted() {
        return bookings.size();
    }

    public int rejected() {
        return errors.size();
    }

    public boolean isClean() {
        return errors.isEmpty();
    }
}
