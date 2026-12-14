package ru.edu.pr13;

import java.util.List;

public class SelfCheck {
    public static void main(String[] args) {
        DocumentProcessor processor = new DocumentProcessor();
        BatchProcessor batchProcessor = new BatchProcessor(processor);
        boolean allPassed = true;

        // Типовое значение.
        allPassed &= check("типовое значение", processor, new Document("T1", 120, "PDF"), true);
        // Нижняя граница дополнительного агрегата: 35 включается.
        allPassed &= check("нижняя граница 35 КБ", processor, new Document("T2", 35, "TXT"), true);
        // Значение ниже порога корректно обрабатывается, но не попадает в дополнительный агрегат.
        allPassed &= check("значение 34 КБ", processor, new Document("T3", 34, "TXT"), true);
        // Ошибочное отрицательное значение.
        allPassed &= check("отрицательный размер", processor, new Document("T4", -1, "PDF"), false);
        // Пустой идентификатор.
        allPassed &= check("пустой идентификатор", processor, new Document(" ", 50, "PDF"), false);

        BatchResult batch = batchProcessor.processAll(List.of(
                new Document("D1", 120, "PDF"),
                new Document("D2", 34, "DOCX"),
                new Document("D3", 35, "TXT"),
                new Document("D4", 800, "PDF")
        ), 3);
        boolean aggregateOk = batch.successCount() == 4 && batch.documentsAtLeast35KbCount() == 3
                && batch.errors().isEmpty();
        System.out.println((aggregateOk ? "PASS" : "FAIL") + " параллельная обработка и агрегаты");
        allPassed &= aggregateOk;

        BatchResult withError = batchProcessor.processAll(List.of(
                new Document("OK", 50, "PDF"),
                new Document("BAD", -5, "PDF"),
                new Document("OK2", 20, "TXT")
        ), 2);
        boolean errorIsolationOk = withError.successCount() == 2 && withError.errors().size() == 1;
        System.out.println((errorIsolationOk ? "PASS" : "FAIL") + " изоляция ошибки отдельного документа");
        allPassed &= errorIsolationOk;

        try {
            batchProcessor.processAll(List.of(), 9);
            System.out.println("FAIL проверка размера пула");
            allPassed = false;
        } catch (IllegalArgumentException expected) {
            System.out.println("PASS проверка размера пула");
        }

        System.out.println(allPassed ? "ИТОГ: PASS" : "ИТОГ: FAIL");
    }

    private static boolean check(String name, DocumentProcessor processor,
                                 Document document, boolean expectedSuccess) {
        try {
            processor.process(document);
            boolean passed = expectedSuccess;
            System.out.println((passed ? "PASS " : "FAIL ") + name);
            return passed;
        } catch (RuntimeException exception) {
            boolean passed = !expectedSuccess;
            System.out.println((passed ? "PASS " : "FAIL ") + name);
            return passed;
        }
    }
}
