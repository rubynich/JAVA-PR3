package ru.edu.pr12;

import java.util.List;

/**
 * Результат мягкой загрузки CSV: принятые запросы и причины отказов.
 */
public record CsvLoadReport(List<NotificationRequest> requests, List<String> errors) {

    public CsvLoadReport {
        requests = List.copyOf(requests);
        errors = List.copyOf(errors);
    }

    public int accepted() {
        return requests.size();
    }

    public int rejected() {
        return errors.size();
    }

    public boolean isClean() {
        return errors.isEmpty();
    }
}
