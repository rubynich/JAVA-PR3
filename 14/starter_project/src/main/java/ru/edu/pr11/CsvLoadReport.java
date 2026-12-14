package ru.edu.pr11;

import java.util.List;

/**
 * Результат мягкой загрузки CSV: принятые строки и причины отказов.
 */
public record CsvLoadReport(List<EmployeePerformance> rows, List<String> errors) {

    public CsvLoadReport {
        rows = List.copyOf(rows);
        errors = List.copyOf(errors);
    }

    public int accepted() {
        return rows.size();
    }

    public int rejected() {
        return errors.size();
    }

    public boolean isClean() {
        return errors.isEmpty();
    }
}
