package ru.edu.pr11;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Тесты сервиса: он собирает ставку, премию и признак срабатывания
 * ограничения варианта 6, а также обслуживает пакетный расчёт.
 */
class BonusServiceTest {

    private final BonusService service = new BonusService();

    @Test
    @DisplayName("Сервис возвращает ставку 22%, премию 22000 и capped=false на штатном лимите 35%")
    void calculateReturnsRateBonusAndCapFlag() {
        BonusResult result = service.calculate(new EmployeePerformance(100_000, 80, 5, 6));

        assertAll(
            () -> assertEquals(0.22, result.rate(), 0.0001),
            () -> assertEquals(22_000.0, result.bonus(), 0.0001),
            () -> assertEquals(22.0, result.ratePercent(), 0.0001),
            () -> assertFalse(result.capped())
        );
    }

    @Test
    @DisplayName("При лимите политики 10% сервис ограничивает премию и ставит capped=true")
    void capIsReportedWhenPolicyLimitIsTighter() {
        BonusPolicy tight = new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.10);
        BonusService cappedService = new BonusService(new BonusCalculator(tight));

        BonusResult result = cappedService.calculate(new EmployeePerformance(100_000, 80, 5, 6));

        assertAll(
            () -> assertTrue(result.capped()),
            () -> assertEquals(10_000.0, result.bonus(), 0.0001),
            () -> assertEquals(0.22, result.rate(), 0.0001)
        );
    }

    @Test
    @DisplayName("Пакетный расчёт сохраняет порядок входного списка")
    void calculateAllKeepsInputOrder() {
        List<EmployeePerformance> input = List.of(
            new EmployeePerformance(100_000, 50, 3, 2),
            new EmployeePerformance(100_000, 80, 4, 2),
            new EmployeePerformance(100_000, 80, 5, 6)
        );

        List<Double> bonuses = service.calculateAll(input).stream()
            .map(BonusResult::bonus)
            .toList();

        assertEquals(List.of(5_000.0, 15_000.0, 22_000.0), bonuses);
    }

    @Test
    @DisplayName("Пустой список даёт пустой результат и нулевую сумму")
    void emptyListIsAllowed() {
        assertAll(
            () -> assertTrue(service.calculateAll(List.of()).isEmpty()),
            () -> assertEquals(0.0, service.totalBonus(List.of()), 0.0001)
        );
    }

    @Test
    @DisplayName("Сумма премий: 5000 + 15000 + 22000 = 42000")
    void totalBonusSumsAllResults() {
        List<EmployeePerformance> input = List.of(
            new EmployeePerformance(100_000, 50, 3, 2),
            new EmployeePerformance(100_000, 80, 4, 2),
            new EmployeePerformance(100_000, 80, 5, 6)
        );

        assertEquals(42_000.0, service.totalBonus(input), 0.0001);
    }

    @Test
    @DisplayName("Сумма учитывает ограничение: лимит 10% на трёх сотрудниках даёт 25000")
    void totalBonusRespectsCap() {
        BonusPolicy tight = new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.10);
        BonusService cappedService = new BonusService(new BonusCalculator(tight));
        List<EmployeePerformance> input = List.of(
            new EmployeePerformance(100_000, 50, 3, 2),
            new EmployeePerformance(100_000, 80, 4, 2),
            new EmployeePerformance(100_000, 80, 5, 6)
        );

        assertEquals(25_000.0, cappedService.totalBonus(input), 0.0001);
    }

    @Test
    @DisplayName("null в данных сотрудника отклоняется с кодом EMPTY_VALUE")
    void nullPerformanceIsRejected() {
        BonusValidationException error = assertThrows(BonusValidationException.class,
            () -> service.calculate(null));

        assertEquals(BonusValidationException.Reason.EMPTY_VALUE, error.reason());
    }

    @Test
    @DisplayName("null вместо списка или элемента списка отклоняется с кодом EMPTY_VALUE")
    void nullListOrElementIsRejected() {
        assertAll(
            () -> assertEquals(BonusValidationException.Reason.EMPTY_VALUE,
                assertThrows(BonusValidationException.class,
                    () -> service.calculateAll(null)).reason()),
            () -> assertEquals(BonusValidationException.Reason.EMPTY_VALUE,
                assertThrows(BonusValidationException.class,
                    () -> service.totalBonus(null)).reason())
        );
    }

    @Test
    @DisplayName("null вместо калькулятора отклоняется с кодом POLICY_INVALID")
    void nullCalculatorIsRejected() {
        BonusValidationException error = assertThrows(BonusValidationException.class,
            () -> new BonusService(null));

        assertEquals(BonusValidationException.Reason.POLICY_INVALID, error.reason());
    }
}
