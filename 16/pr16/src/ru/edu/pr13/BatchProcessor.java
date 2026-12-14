package ru.edu.pr13;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class BatchProcessor {
    private final DocumentProcessor processor;

    public BatchProcessor(DocumentProcessor processor) {
        if (processor == null) {
            throw new IllegalArgumentException("DocumentProcessor не задан");
        }
        this.processor = processor;
    }

    public BatchResult processAll(List<Document> documents, int poolSize) {
        if (documents == null) {
            throw new IllegalArgumentException("Список документов отсутствует");
        }
        if (poolSize < 1 || poolSize > 8) {
            throw new IllegalArgumentException("Размер пула должен быть от 1 до 8");
        }

        BatchResult result = new BatchResult();
        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        List<Future<ProcessingResult>> futures = new ArrayList<>();

        try {
            for (Document document : documents) {
                Callable<ProcessingResult> task = () -> processor.process(document);
                futures.add(executor.submit(task));
            }

            // Вычисление выполняется в задачах, агрегирование — после получения Future.
            for (int i = 0; i < futures.size(); i++) {
                Document document = documents.get(i);
                try {
                    futures.get(i).get();
                    result.registerSuccess(document);
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    String message = cause == null ? exception.getMessage() : cause.getMessage();
                    result.registerError(document == null ? null : document.id(), message);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    result.registerError(document == null ? null : document.id(), "Ожидание результата прервано");
                    break;
                }
            }
        } finally {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        return result;
    }
}
