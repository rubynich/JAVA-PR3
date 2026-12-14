package ru.edu.pr13;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Чтение набора бронирований из CSV-файла с разделителем «;».
 *
 * Формат строки: {@code id;room;employee;start;end;purpose}, где дата-время
 * записывается по ISO: {@code 2026-03-10T09:00}.
 *
 * Класс отвечает только за разбор формата. Длительность и прошлое
 * проверяет {@link BookingValidator}: данные можно прочитать, но
 * забронировать по ним нельзя.
 */
public final class CsvBookingReader {

    public static final String DELIMITER = ";";
    private static final int COLUMNS = 6;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /** Строгий режим: первая же ошибка формата прерывает загрузку. */
    public List<Booking> read(Path file) throws IOException {
        List<String> lines = readLines(file);
        List<Booking> bookings = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        boolean headerSkipped = false;

        for (int index = 0; index < lines.size(); index++) {
            int lineNumber = index + 1;
            String line = lines.get(index);
            if (isSkippable(line)) {
                continue;
            }
            if (!headerSkipped) {
                headerSkipped = true;
                if (line.toLowerCase().startsWith("id" + DELIMITER)) {
                    continue;
                }
            }
            Booking booking = parseLine(line, lineNumber);
            if (!seenIds.add(booking.id())) {
                throw new CsvParseException(lineNumber,
                    "повтор идентификатора " + booking.id());
            }
            bookings.add(booking);
        }
        return bookings;
    }

    /** Мягкий режим: ошибочные строки попадают в отчёт, остальные загружаются. */
    public CsvLoadReport load(Path file) throws IOException {
        List<String> lines = readLines(file);
        List<Booking> bookings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        boolean headerSkipped = false;

        for (int index = 0; index < lines.size(); index++) {
            int lineNumber = index + 1;
            String line = lines.get(index);
            if (isSkippable(line)) {
                continue;
            }
            if (!headerSkipped) {
                headerSkipped = true;
                if (line.toLowerCase().startsWith("id" + DELIMITER)) {
                    continue;
                }
            }
            try {
                Booking booking = parseLine(line, lineNumber);
                if (!seenIds.add(booking.id())) {
                    throw new CsvParseException(lineNumber,
                        "повтор идентификатора " + booking.id());
                }
                bookings.add(booking);
            } catch (CsvParseException | BookingValidationException error) {
                errors.add(error.getMessage());
            }
        }
        return new CsvLoadReport(bookings, errors);
    }

    private Booking parseLine(String line, int lineNumber) {
        String[] parts = line.split(DELIMITER, -1);
        if (parts.length != COLUMNS) {
            throw new CsvParseException(lineNumber,
                "ожидалось %d колонок, получено %d".formatted(COLUMNS, parts.length));
        }

        String id = required(parts[0], "id", lineNumber);
        String room = required(parts[1], "room", lineNumber);
        String employee = required(parts[2], "employee", lineNumber);
        String startText = required(parts[3], "start", lineNumber);
        String endText = required(parts[4], "end", lineNumber);
        String purpose = parts[5].trim();

        LocalDateTime start = parseMoment(startText, "start", lineNumber);
        LocalDateTime end = parseMoment(endText, "end", lineNumber);

        TimeSlot slot;
        try {
            slot = new TimeSlot(start, end);
        } catch (IllegalArgumentException error) {
            throw new CsvParseException(lineNumber, "некорректный интервал: " + error.getMessage());
        }

        try {
            return new Booking(id, room, employee, slot, purpose);
        } catch (BookingValidationException error) {
            throw new CsvParseException(lineNumber, error.getMessage());
        }
    }

    private LocalDateTime parseMoment(String text, String column, int lineNumber) {
        try {
            return LocalDateTime.parse(text, DATE_TIME);
        } catch (DateTimeParseException error) {
            throw new CsvParseException(lineNumber,
                "колонка %s: ожидался формат 2026-03-10T09:00, получено «%s»".formatted(column, text));
        }
    }

    private String required(String value, String column, int lineNumber) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new CsvParseException(lineNumber, "пустое значение в колонке " + column);
        }
        return trimmed;
    }

    private boolean isSkippable(String line) {
        String trimmed = line.trim();
        return trimmed.isEmpty() || trimmed.startsWith("#");
    }

    private List<String> readLines(Path file) throws IOException {
        if (file == null) {
            throw new CsvParseException(0, "путь к файлу не задан");
        }
        if (!Files.exists(file)) {
            throw new CsvParseException(0, "файл не найден: " + file.toAbsolutePath());
        }
        return Files.readAllLines(file, StandardCharsets.UTF_8);
    }
}
