package ru.edu.pr12;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Загрузка CSV: мягкий режим собирает ошибки, строгий — останавливается на
 * первой строке с номером. Формат адресата проверяет канал, а не читатель.
 */
class CsvNotificationReaderTest {

    private final CsvNotificationReader reader = new CsvNotificationReader();

    private static Path sampleFile() {
        return Path.of("data", "sample.csv");
    }

    @Test
    @DisplayName("sample.csv: мягкий режим принимает 6 строк и отклоняет 5")
    void sampleSoftModeReportsAllProblems() throws IOException {
        CsvLoadReport report = reader.load(sampleFile());

        assertAll(
            () -> assertEquals(6, report.accepted()),
            () -> assertEquals(5, report.rejected()),
            () -> assertFalse(report.isClean())
        );
    }

    @Test
    @DisplayName("sample.csv: ошибки содержат номера строк 8–12 и причины")
    void sampleErrorsExplainReasonAndLine() throws IOException {
        List<String> errors = reader.load(sampleFile()).errors();

        assertAll(
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 8:") && e.contains("type"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 9:") && e.contains("recipient"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 10:") && e.contains("message"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 11:") && e.contains("XMPP"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 12:") && e.contains("колонки")))
        );
    }

    @Test
    @DisplayName("sample.csv: принятые строки равны ожидаемым шести запросам")
    void sampleAcceptedRowsAreExact() throws IOException {
        List<NotificationRequest> rows = reader.load(sampleFile()).requests();

        assertEquals(List.of(
            new NotificationRequest(ChannelType.EMAIL, "user@example.com", "Meeting moved"),
            new NotificationRequest(ChannelType.SMS, "+79990000000", "Code 1234"),
            new NotificationRequest(ChannelType.INTERNAL, "u-100", "Task updated"),
            new NotificationRequest(ChannelType.PUSH, "dev-abc123", "Build finished"),
            new NotificationRequest(ChannelType.EMAIL, "bad-address", "Short notice"),
            new NotificationRequest(ChannelType.EMAIL, "bad-address",
                "This message is deliberately longer than thirty-five characters")
        ), rows);
    }

    @Test
    @DisplayName("sample.csv: строгий режим падает на первой ошибке — строке 8")
    void strictModeStopsOnFirstError() {
        CsvParseException error = assertThrows(CsvParseException.class,
            () -> reader.read(sampleFile()));

        assertAll(
            () -> assertEquals(8, error.lineNumber()),
            () -> assertTrue(error.getMessage().startsWith("Строка 8:")),
            () -> assertTrue(error.getMessage().contains("type"))
        );
    }

    @Test
    @DisplayName("Отсутствующий файл и null-путь — контролируемые ошибки с номером 0")
    void missingAndNullFilesAreControlled(@TempDir Path tempDir) {
        CsvParseException missing = assertThrows(CsvParseException.class,
            () -> reader.load(tempDir.resolve("no-such-file.csv")));
        CsvParseException nullPath = assertThrows(CsvParseException.class,
            () -> reader.read(null));

        assertAll(
            () -> assertEquals(0, missing.lineNumber()),
            () -> assertTrue(missing.getMessage().contains("не найден")),
            () -> assertEquals(0, nullPath.lineNumber())
        );
    }

    @Test
    @DisplayName("Пустой файл и файл из комментариев дают пустой отчёт без ошибок")
    void emptyAndCommentOnlyFilesAreClean(@TempDir Path tempDir) throws IOException {
        Path empty = tempDir.resolve("empty.csv");
        Files.writeString(empty, "", StandardCharsets.UTF_8);
        Path comments = tempDir.resolve("comments.csv");
        Files.writeString(comments, "# заголовок\n\n# ещё комментарий\n", StandardCharsets.UTF_8);

        assertAll(
            () -> assertTrue(reader.load(empty).isClean()),
            () -> assertEquals(0, reader.load(empty).accepted()),
            () -> assertTrue(reader.load(comments).isClean()),
            () -> assertEquals(0, reader.load(comments).accepted())
        );
    }

    @Test
    @DisplayName("Файл без заголовка загружается, если первая строка — данные")
    void headerIsOptional(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("no-header.csv");
        Files.writeString(file, "EMAIL;user@example.com;Meeting moved\n", StandardCharsets.UTF_8);

        assertEquals(List.of(new NotificationRequest(ChannelType.EMAIL, "user@example.com", "Meeting moved")),
            reader.read(file));
    }

    @Test
    @DisplayName("Регистр типа, пробелы и комментарии не мешают разбору")
    void caseAndWhitespaceAreTolerated(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("spaces.csv");
        Files.writeString(file,
            "# comment\n\n  email ; user@example.com ; Meeting moved  \n",
            StandardCharsets.UTF_8);

        assertEquals(List.of(new NotificationRequest(ChannelType.EMAIL, "user@example.com", "Meeting moved")),
            reader.read(file));
    }

    @Test
    @DisplayName("Строка с неверным числом колонок отклоняется с номером строки")
    void wrongColumnCountIsReported(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("broken.csv");
        Files.writeString(file, "type;recipient;message\nEMAIL;user@example.com\n", StandardCharsets.UTF_8);

        CsvParseException error = assertThrows(CsvParseException.class, () -> reader.read(file));

        assertEquals(2, error.lineNumber());
        assertTrue(error.getMessage().contains("ожидалось 3 колонки"));
    }

    @Test
    @DisplayName("Неизвестный тип канала отклоняется с номером строки")
    void unknownTypeIsReported(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("unknown.csv");
        Files.writeString(file, "XMPP;user@example.com;Hi\n", StandardCharsets.UTF_8);

        CsvParseException error = assertThrows(CsvParseException.class, () -> reader.read(file));

        assertEquals(1, error.lineNumber());
        assertTrue(error.getMessage().contains("XMPP"));
        assertTrue(error.getMessage().contains("EMAIL"));
    }

    @Test
    @DisplayName("Пустое сообщение и сообщение длиннее 500 символов отклоняются мягким режимом")
    void blankAndTooLongMessagesAreCollected(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("soft.csv");
        Files.writeString(file,
            "type;recipient;message\n"
                + "EMAIL;user@example.com;   \n"
                + "EMAIL;user@example.com;" + "x".repeat(501) + "\n"
                + "SMS;+79990000000;Code 1234\n",
            StandardCharsets.UTF_8);

        CsvLoadReport report = reader.load(file);

        assertAll(
            () -> assertEquals(1, report.accepted()),
            () -> assertEquals(2, report.rejected()),
            () -> assertTrue(report.errors().get(0).startsWith("Строка 2:") && report.errors().get(0).contains("message")),
            () -> assertTrue(report.errors().get(1).startsWith("Строка 3:") && report.errors().get(1).contains("длиннее"))
        );
    }
}
