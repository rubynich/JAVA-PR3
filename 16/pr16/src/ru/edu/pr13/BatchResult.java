package ru.edu.pr13;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

public class BatchResult {
    // Индивидуальное правило варианта 6: учитываются документы от 35 КБ включительно.
    public static final int AGGREGATE_SIZE_LIMIT_KB = 35;

    private final AtomicInteger success = new AtomicInteger();
    private final AtomicInteger documentsAtLeast35Kb = new AtomicInteger();
    private final ConcurrentMap<String, String> errors = new ConcurrentHashMap<>();

    public void registerSuccess(Document document) {
        success.incrementAndGet();
        if (document.sizeKb() >= AGGREGATE_SIZE_LIMIT_KB) {
            documentsAtLeast35Kb.incrementAndGet();
        }
    }

    public void registerError(String id, String message) {
        String key = (id == null || id.isBlank()) ? "UNKNOWN" : id;
        errors.put(key, message == null ? "Неизвестная ошибка" : message);
    }

    public int successCount() {
        return success.get();
    }

    public int documentsAtLeast35KbCount() {
        return documentsAtLeast35Kb.get();
    }

    public ConcurrentMap<String, String> errors() {
        return new ConcurrentHashMap<>(errors);
    }
}
