package ru.edu.pr11;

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
 * Тесты загрузки CSV: мягкий режим собирает все ошибки в отчёт,
 * строгий — прерывается на первой строке с номером строки.
 */
class CsvEmployeeReaderTest {

    private final CsvEmployeeReader reader = new CsvEmployeeReader();

    private static Path sampleFile() {
        return Path.of("data", "sample.csv");
    }

    @Test
    @DisplayName("sample.csv: мягкий режим принимает 7 строк и отклоняет 4")
    void sampleFileSoftModeReportsAllProblems() throws IOException {
        CsvLoadReport report = reader.load(sampleFile());

        assertAll(
            () -> assertEquals(7, report.accepted()),
            () -> assertEquals(4, report.rejected()),
            () -> assertFalse(report.isClean())
        );
    }

    @Test
    @DisplayName("sample.csv: каждая отклонённая строка имеет понятную причину и номер строки")
    void sampleFileErrorsExplainReasonAndLine() throws IOException {
        CsvLoadReport report = reader.load(sampleFile());
        List<String> errors = report.errors();

        assertAll(
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 10:") && e.contains("salary"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 11:") && e.contains("kpi"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 12:") && e.contains("Рейтинг"))),
            () -> assertTrue(errors.stream().anyMatch(e -> e.startsWith("Строка 5:") && e.contains("KPI")))
        );
    }

    @Test
    @DisplayName("sample.csv: принятые строки сохраняют значения исходного файла")
    void sampleFileKeepsValidRows() throws IOException {
        List<EmployeePerformance> rows = reader.load(sampleFile()).rows();

        assertAll(
            () -> assertEquals(7, rows.size()),
            () -> assertEquals(new EmployeePerformance(100_000, 79.99, 4, 2), rows.get(0)),
            () -> assertEquals(new EmployeePerformance(100_000, 80.00, 4, 2), rows.get(1)),
            () -> assertEquals(new EmployeePerformance(100_000, 100, 5, 6), rows.get(2)),
            () -> assertEquals(new EmployeePerformance(100_000, 50, 5, 6), rows.get(3)),
            () -> assertEquals(new EmployeePerformance(120_000, 80, 5, 6), rows.get(4)),
            () -> assertEquals(new EmployeePerformance(90_000, 80, 5, 0), rows.get(5)),
            () -> assertEquals(new EmployeePerformance(100_000, 100, 1, 0), rows.get(6))
        );
    }

    @Test
    @DisplayName("Строгий режим падает на первой ошибке с номером строки 5")
    void strictModeStopsOnFirstError() {
        CsvParseException error = assertThrows(CsvParseException.class,
            () -> reader.read(sampleFile()));

        assertAll(
            () -> assertEquals(5, error.lineNumber()),
            () -> assertTrue(error.getMessage().startsWith("Строка 5:")),
            () -> assertTrue(error.getMessage().contains("KPI"))
        );
    }

    @Test
    @DisplayName("Отсутствующий файл — контролируемая ошибка CsvParseException")
    void missingFileIsReportedAsParseException(@TempDir Path tempDir) {
        Path missing = tempDir.resolve("no-such-file.csv");

        CsvParseException error = assertThrows(CsvParseException.class,
            () -> reader.load(missing));

        assertEquals(0, error.lineNumber());
        assertTrue(error.getMessage().contains("файл не найден"));
    }

    @Test
    @DisplayName("null вместо пути — контролируемая ошибка")
    void nullPathIsRejected(@TempDir Path tempDir) {
        CsvParseException error = assertThrows(CsvParseException.class,
            () -> reader.read(null));

        assertEquals(0, error.lineNumber());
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
        Files.writeString(file, "100000;80;4;2\n", StandardCharsets.UTF_8);

        List<EmployeePerformance> rows = reader.read(file);

        assertEquals(List.of(new EmployeePerformance(100_000, 80, 4, 2)), rows);
    }

    @Test
    @DisplayName("Строка с неверным числом колонок отклоняется с номером строки")
    void wrongColumnCountIsReported(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("broken.csv");
        Files.writeString(file, "salary;kpi;rating;years\n100000;80;4\n", StandardCharsets.UTF_8);

        CsvParseException error = assertThrows(CsvParseException.class, () -> reader.read(file));

        assertEquals(2, error.lineNumber());
        assertTrue(error.getMessage().contains("ожидалось 4 колонки"));
    }

    @Test
    @DisplayName("Пустое значение и нецелый рейтинг попадают в мягкий отчёт с номерами строк")
    void softModeCollectsEmptyAndTypeErrors(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("soft.csv");
        Files.writeString(file,
            "salary;kpi;rating;years\n"
                + "100000;;4;2\n"
                + "100000;80;4.5;2\n"
                + "100000;80;4;2\n",
            StandardCharsets.UTF_8);

        CsvLoadReport report = reader.load(file);

        assertAll(
            () -> assertEquals(1, report.accepted()),
            () -> assertEquals(2, report.rejected()),
            () -> assertTrue(report.errors().get(0).startsWith("Строка 2:") && report.errors().get(0).contains("kpi")),
            () -> assertTrue(report.errors().get(1).startsWith("Строка 3:") && report.errors().get(1).contains("rating"))
        );
    }

    @Test
    @DisplayName("Пробелы вокруг значений и завершающие пробелы строк не мешают разбору")
    void whitespaceIsTrimmed(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("spaces.csv");
        Files.writeString(file, "salary;kpi;rating;years\n 100000 ; 80 ; 4 ; 2 \n", StandardCharsets.UTF_8);

        assertEquals(List.of(new EmployeePerformance(100_000, 80, 4, 2)), reader.read(file));
    }
}
