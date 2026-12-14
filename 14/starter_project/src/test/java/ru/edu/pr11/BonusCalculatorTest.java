package ru.edu.pr11;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Тесты расчёта премии. Каждый дефект исходного кода закрыт отдельным
 * тестом: отрицательный оклад, граница 80.00, отсутствие ограничения
 * варианта 6 и отсутствие проверки null.
 */
class BonusCalculatorTest {

    private final BonusCalculator calculator = new BonusCalculator();

    @Test
    @DisplayName("Типовой случай: 100000 × 5% = 5000")
    void typicalCase() {
        assertEquals(5_000.0, calculator.calculate(new EmployeePerformance(100_000, 50, 3, 2)), 0.0001);
    }

    @Test
    @DisplayName("Граница KPI 80.00 даёт повышенную ставку 15% (дефект был в > 80)")
    void kpiAtBoundaryUsesHighRate() {
        assertEquals(15_000.0, calculator.calculate(new EmployeePerformance(100_000, 80.00, 4, 2)), 0.0001);
    }

    @Test
    @DisplayName("KPI 79.99 остаётся на базовой ставке 5%")
    void kpiBelowBoundaryUsesLowRate() {
        assertEquals(5_000.0, calculator.calculate(new EmployeePerformance(100_000, 79.99, 4, 2)), 0.0001);
    }

    @Test
    @DisplayName("Рейтинг 5 добавляет 5%: 10% от оклада")
    void topRatingAddsBonus() {
        assertEquals(10_000.0, calculator.calculate(new EmployeePerformance(100_000, 50, 5, 2)), 0.0001);
    }

    @Test
    @DisplayName("Стаж больше 5 лет добавляет 2%, ровно 5 лет — нет")
    void experienceBonusAppliesAboveThreshold() {
        assertAll(
            () -> assertEquals(7_000.0,
                calculator.calculate(new EmployeePerformance(100_000, 50, 3, 6)), 0.0001),
            () -> assertEquals(5_000.0,
                calculator.calculate(new EmployeePerformance(100_000, 50, 3, 5)), 0.0001)
        );
    }

    @Test
    @DisplayName("Максимальная ставка 22% от оклада: 22000")
    void maxRateCombination() {
        assertEquals(22_000.0, calculator.calculate(new EmployeePerformance(100_000, 80, 5, 6)), 0.0001);
    }

    @Test
    @DisplayName("Ограничение варианта 6 равно 35% оклада")
    void variant6CapIsThirtyFivePercent() {
        assertEquals(0.35, calculator.policy().maxBonusShare(), 0.0001);
    }

    @Test
    @DisplayName("Ограничение срабатывает, когда ставка выше лимита политики")
    void capIsAppliedWhenRateExceedsLimit() {
        BonusPolicy tight = new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.10);
        BonusCalculator capped = new BonusCalculator(tight);

        assertEquals(10_000.0, capped.calculate(new EmployeePerformance(100_000, 80, 5, 6)), 0.0001);
    }

    @Test
    @DisplayName("На действующих ставках ограничение 35% не искажает результат")
    void capDoesNotDistortNormalCases() {
        assertEquals(22_000.0, calculator.calculate(new EmployeePerformance(100_000, 80, 5, 6)), 0.0001);
        assertEquals(5_000.0, calculator.calculate(new EmployeePerformance(100_000, 50, 3, 2)), 0.0001);
    }

    @Test
    @DisplayName("Результат округляется до копеек: 33333.33 × 15% = 5000.00")
    void resultIsRoundedToKopecks() {
        assertEquals(5_000.00, calculator.calculate(new EmployeePerformance(33_333.33, 80, 4, 2)), 0.0001);
    }

    @Test
    @DisplayName("Нулевой оклад даёт нулевую премию без исключения")
    void zeroSalaryGivesZeroBonus() {
        assertEquals(0.0, calculator.calculate(new EmployeePerformance(0, 80, 5, 6)), 0.0001);
    }

    @Test
    @DisplayName("Отрицательный оклад отклоняется, а не даёт премию 0 (дефект исходного кода)")
    void negativeSalaryIsRejectedInsteadOfZero() {
        BonusValidationException error = assertThrows(BonusValidationException.class,
            () -> calculator.calculate(new EmployeePerformance(-1, 80, 4, 2)));

        assertEquals(BonusValidationException.Reason.SALARY_INVALID, error.reason());
    }

    @Test
    @DisplayName("null вместо данных отклоняется контролируемой ошибкой")
    void nullPerformanceIsRejected() {
        BonusValidationException error = assertThrows(BonusValidationException.class,
            () -> calculator.calculate(null));

        assertEquals(BonusValidationException.Reason.EMPTY_VALUE, error.reason());
    }

    @ParameterizedTest(name = "Оклад {0}, KPI {1}, рейтинг {2}, стаж {3} → премия {4}")
    @CsvSource({
        "100000, 50,    3, 2, 5000.0",
        "100000, 79.99, 4, 2, 5000.0",
        "100000, 80.00, 4, 2, 15000.0",
        "100000, 100,   5, 6, 22000.0",
        "100000, 79.99, 5, 6, 12000.0",
        "120000, 80,    5, 6, 26400.0",
        "90000,  80,    5, 0, 18000.0",
        "0,      100,   5, 6, 0.0"
    })
    @DisplayName("Параметризованная таблица ставок и премий")
    void bonusTable(double salary, double kpi, int rating, int years, double expectedBonus) {
        assertEquals(expectedBonus,
            calculator.calculate(new EmployeePerformance(salary, kpi, rating, years)), 0.0001);
    }
}
