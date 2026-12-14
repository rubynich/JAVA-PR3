package ru.edu.pr11;

/**
 * Контролируемая ошибка разбора входного файла с номером строки.
 */
public class CsvParseException extends RuntimeException {

    private final int lineNumber;

    public CsvParseException(int lineNumber, String message) {
        super("Строка " + lineNumber + ": " + message);
        this.lineNumber = lineNumber;
    }

    public int lineNumber() {
        return lineNumber;
    }
}
