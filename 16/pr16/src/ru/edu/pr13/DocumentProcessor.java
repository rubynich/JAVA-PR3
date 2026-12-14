package ru.edu.pr13;

public class DocumentProcessor {
    public ProcessingResult process(Document document) {
        if (document == null) {
            throw new IllegalArgumentException("Документ отсутствует");
        }
        if (document.id() == null || document.id().isBlank()) {
            throw new IllegalArgumentException("Пустой идентификатор документа");
        }
        if (document.sizeKb() < 0) {
            throw new IllegalArgumentException("Размер документа не может быть отрицательным");
        }
        if (document.type() == null || document.type().isBlank()) {
            throw new IllegalArgumentException("Не указан тип документа");
        }

        long checksum = (long) document.id().hashCode() * 31 + document.sizeKb();
        return new ProcessingResult(document.id(), checksum);
    }
}
