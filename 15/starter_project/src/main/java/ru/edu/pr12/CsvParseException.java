package ru.edu.pr12;

/**
 * Ошибка разбора CSV с номером строки.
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
