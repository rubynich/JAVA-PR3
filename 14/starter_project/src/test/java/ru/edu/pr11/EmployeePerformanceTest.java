package ru.edu.pr11;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Тесты модели входных данных: дефект исходного кода «salary < 0 → премия 0»
 * воспроизводится здесь и закрывается отказом на уровне записи.
 */
class EmployeePerformanceTest {

    @Test
    @DisplayName("Корректные значения принимаются и сохраняются без искажений")
    void validValuesAreAccepted() {
        EmployeePerformance performance = new EmployeePerformance(100_000, 80.0, 5, 6);

        assertAll(
            () -> assertEquals(100_000, performance.salary(), 0.0001),
            () -> assertEquals(80.0, performance.kpiPercent(), 0.0001),
            () -> assertEquals(5, performance.rating()),
            () -> assertEquals(6, performance.years()),
            () -> assertEquals(true, performance.topRating()),
            () -> assertEquals(true, performance.experienced(5))
        );
    }

    @Test
    @DisplayName("Нулевой оклад допустим: премия будет нулевой, но это не ошибка данных")
    void zeroSalaryIsAllowed() {
        assertDoesNotThrow(() -> new EmployeePerformance(0, 80, 4, 2));
    }

    @Test
    @DisplayName("Отрицательный оклад отклоняется с кодом SALARY_INVALID")
    void negativeSalaryIsRejected() {
        BonusValidationException error = assertThrows(BonusValidationException.class,
            () -> new EmployeePerformance(-1, 80, 4, 2));

        assertEquals(BonusValidationException.Reason.SALARY_INVALID, error.reason());
    }

    @Test
    @DisplayName("NaN и бесконечность в окладе отклоняются")
    void nonFiniteSalaryIsRejected() {
        assertAll(
            () -> assertEquals(BonusValidationException.Reason.SALARY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new EmployeePerformance(Double.NaN, 80, 4, 2)).reason()),
            () -> assertEquals(BonusValidationException.Reason.SALARY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new EmployeePerformance(Double.POSITIVE_INFINITY, 80, 4, 2)).reason())
        );
    }

    @Test
    @DisplayName("KPI -1 отклоняется, нижняя граница 0 допустима")
    void kpiBelowZeroIsRejected() {
        assertEquals(BonusValidationException.Reason.KPI_INVALID,
            assertThrows(BonusValidationException.class,
                () -> new EmployeePerformance(100_000, -1, 4, 2)).reason());
        assertDoesNotThrow(() -> new EmployeePerformance(100_000, 0, 4, 2));
    }

    @Test
    @DisplayName("KPI 100.01 отклоняется, верхняя граница 100 допустима")
    void kpiAboveHundredIsRejected() {
        assertEquals(BonusValidationException.Reason.KPI_INVALID,
            assertThrows(BonusValidationException.class,
                () -> new EmployeePerformance(100_000, 100.01, 4, 2)).reason());
        assertDoesNotThrow(() -> new EmployeePerformance(100_000, 100, 4, 2));
    }

    @ParameterizedTest(name = "Рейтинг {0} вне диапазона 1..5 отклоняется")
    @ValueSource(ints = {0, -1, 6, 9})
    void ratingOutOfRangeIsRejected(int rating) {
        assertEquals(BonusValidationException.Reason.RATING_INVALID,
            assertThrows(BonusValidationException.class,
                () -> new EmployeePerformance(100_000, 80, rating, 2)).reason());
    }

    @Test
    @DisplayName("Отрицательный стаж отклоняется, ноль допустим")
    void negativeYearsIsRejected() {
        assertEquals(BonusValidationException.Reason.YEARS_INVALID,
            assertThrows(BonusValidationException.class,
                () -> new EmployeePerformance(100_000, 80, 4, -1)).reason());
        assertDoesNotThrow(() -> new EmployeePerformance(100_000, 80, 4, 0));
    }
}
