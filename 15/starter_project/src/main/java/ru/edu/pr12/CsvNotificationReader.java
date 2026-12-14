package ru.edu.pr12;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Чтение запросов на уведомление из CSV с разделителем «;».
 *
 * Формат: {@code type;recipient;message}. Проверяется структура строки,
 * известность типа канала и общие данные запроса. Формат адресата намеренно
 * не проверяется: это ответственность конкретного канала, поэтому строка
 * с плохим email остаётся в наборе и демонстрирует отказ канала.
 */
public final class CsvNotificationReader {

    public static final String DELIMITER = ";";
    private static final int COLUMNS = 3;

    /** Строгий режим: первая ошибка прерывает загрузку. */
    public List<NotificationRequest> read(Path file) throws IOException {
        List<String> lines = readLines(file);
        List<NotificationRequest> requests = new ArrayList<>();
        boolean headerSkipped = false;

        for (int index = 0; index < lines.size(); index++) {
            int lineNumber = index + 1;
            String line = lines.get(index);
            if (isSkippable(line)) {
                continue;
            }
            if (!headerSkipped) {
                headerSkipped = true;
                if (line.toLowerCase(Locale.ROOT).startsWith("type" + DELIMITER)) {
                    continue;
                }
            }
            requests.add(parseLine(line, lineNumber));
        }
        return requests;
    }

    /** Мягкий режим: ошибочные строки попадают в отчёт, остальные загружаются. */
    public CsvLoadReport load(Path file) throws IOException {
        List<String> lines = readLines(file);
        List<NotificationRequest> requests = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        boolean headerSkipped = false;

        for (int index = 0; index < lines.size(); index++) {
            int lineNumber = index + 1;
            String line = lines.get(index);
            if (isSkippable(line)) {
                continue;
            }
            if (!headerSkipped) {
                headerSkipped = true;
                if (line.toLowerCase(Locale.ROOT).startsWith("type" + DELIMITER)) {
                    continue;
                }
            }
            try {
                requests.add(parseLine(line, lineNumber));
            } catch (CsvParseException error) {
                errors.add(error.getMessage());
            }
        }
        return new CsvLoadReport(requests, errors);
    }

    private NotificationRequest parseLine(String line, int lineNumber) {
        String[] parts = line.split(DELIMITER, -1);
        if (parts.length != COLUMNS) {
            throw new CsvParseException(lineNumber,
                "ожидалось %d колонки, получено %d".formatted(COLUMNS, parts.length));
        }
        ChannelType type = parseType(required(parts[0], "type", lineNumber), lineNumber);
        String recipient = required(parts[1], "recipient", lineNumber);
        String message = required(parts[2], "message", lineNumber);

        NotificationRequest request = new NotificationRequest(type, recipient, message);
        String commonError = request.commonError();
        if (commonError != null) {
            throw new CsvParseException(lineNumber, commonError);
        }
        return request;
    }

    private ChannelType parseType(String text, int lineNumber) {
        try {
            return ChannelType.valueOf(text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new CsvParseException(lineNumber,
                "неизвестный тип канала «%s» (допустимо: EMAIL, SMS, INTERNAL, PUSH)".formatted(text));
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
