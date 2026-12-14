package ru.edu.pr13;

/**
 * Контролируемая ошибка разбора входного файла.
 *
 * Хранит номер строки, чтобы пользователь видел конкретное место ошибки,
 * а не «файл не прочитан».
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
