package ru.edu.pr11;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Чтение набора сотрудников из CSV с разделителем «;».
 *
 * Формат: {@code salary;kpi;rating;years}. Числовые поля разбираются
 * отдельно от предметных правил: строка «-1» читается как число и затем
 * отклоняется {@link EmployeePerformance}. Ошибка разбора и ошибка правила
 * обе попадают в отчёт с номером строки, поэтому пользователь видит
 * конкретное место проблемы.
 */
public final class CsvEmployeeReader {

    public static final String DELIMITER = ";";
    private static final int COLUMNS = 4;

    /** Строгий режим: первая ошибка прерывает загрузку. */
    public List<EmployeePerformance> read(Path file) throws IOException {
        List<String> lines = readLines(file);
        List<EmployeePerformance> rows = new ArrayList<>();
        boolean headerSkipped = false;

        for (int index = 0; index < lines.size(); index++) {
            int lineNumber = index + 1;
            String line = lines.get(index);
            if (isSkippable(line)) {
                continue;
            }
            if (!headerSkipped) {
                headerSkipped = true;
                if (line.toLowerCase().startsWith("salary" + DELIMITER)) {
                    continue;
                }
            }
            rows.add(parseLine(line, lineNumber));
        }
        return rows;
    }

    /** Мягкий режим: ошибочные строки попадают в отчёт, остальные загружаются. */
    public CsvLoadReport load(Path file) throws IOException {
        List<String> lines = readLines(file);
        List<EmployeePerformance> rows = new ArrayList<>();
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
                if (line.toLowerCase().startsWith("salary" + DELIMITER)) {
                    continue;
                }
            }
            try {
                rows.add(parseLine(line, lineNumber));
            } catch (CsvParseException | BonusValidationException error) {
                errors.add(error.getMessage());
            }
        }
        return new CsvLoadReport(rows, errors);
    }

    private EmployeePerformance parseLine(String line, int lineNumber) {
        String[] parts = line.split(DELIMITER, -1);
        if (parts.length != COLUMNS) {
            throw new CsvParseException(lineNumber,
                "ожидалось %d колонки, получено %d".formatted(COLUMNS, parts.length));
        }
        String salaryText = required(parts[0], "salary", lineNumber);
        String kpiText = required(parts[1], "kpi", lineNumber);
        String ratingText = required(parts[2], "rating", lineNumber);
        String yearsText = required(parts[3], "years", lineNumber);

        double salary = parseDouble(salaryText, "salary", lineNumber);
        double kpi = parseDouble(kpiText, "kpi", lineNumber);
        int rating = parseInt(ratingText, "rating", lineNumber);
        int years = parseInt(yearsText, "years", lineNumber);

        try {
            return new EmployeePerformance(salary, kpi, rating, years);
        } catch (BonusValidationException error) {
            throw new CsvParseException(lineNumber, error.getMessage());
        }
    }

    private double parseDouble(String text, String column, int lineNumber) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException error) {
            throw new CsvParseException(lineNumber,
                "колонка %s: ожидалось число, получено «%s»".formatted(column, text));
        }
    }

    private int parseInt(String text, String column, int lineNumber) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException error) {
            throw new CsvParseException(lineNumber,
                "колонка %s: ожидалось целое число, получено «%s»".formatted(column, text));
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
