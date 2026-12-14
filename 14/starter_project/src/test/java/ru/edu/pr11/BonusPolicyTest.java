package ru.edu.pr11;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Тесты правила ставки и ограничения варианта 6.
 * Именно здесь зафиксировано, что 80.00 относится к повышенной ставке.
 */
class BonusPolicyTest {

    private final BonusPolicy policy = BonusPolicy.variant6();

    @Test
    @DisplayName("Политика варианта 6: ставки 5%/15% и лимит премии 35%")
    void variant6Thresholds() {
        assertAll(
            () -> assertEquals(80.0, policy.kpiThreshold(), 0.0001),
            () -> assertEquals(0.05, policy.lowRate(), 0.0001),
            () -> assertEquals(0.15, policy.highRate(), 0.0001),
            () -> assertEquals(0.35, policy.maxBonusShare(), 0.0001),
            () -> assertEquals(38, BonusPolicy.VARIANT + 32)
        );
    }

    @Test
    @DisplayName("Граница KPI: 79.99 → 5%, 80.00 → 15%")
    void kpiBoundaryIsInclusive() {
        assertAll(
            () -> assertEquals(0.05, policy.rateFor(79.99, 4, 2), 0.0001),
            () -> assertEquals(0.15, policy.rateFor(80.00, 4, 2), 0.0001)
        );
    }

    @Test
    @DisplayName("Рейтинг 5 добавляет 5%, рейтинг 4 — нет")
    void ratingBonus() {
        assertAll(
            () -> assertEquals(0.10, policy.rateFor(50, 5, 2), 0.0001),
            () -> assertEquals(0.05, policy.rateFor(50, 4, 2), 0.0001)
        );
    }

    @Test
    @DisplayName("Стаж больше 5 лет: 5 лет — без надбавки, 6 лет — +2%")
    void experienceBoundary() {
        assertAll(
            () -> assertEquals(0.05, policy.rateFor(50, 3, 5), 0.0001),
            () -> assertEquals(0.07, policy.rateFor(50, 3, 6), 0.0001)
        );
    }

    @Test
    @DisplayName("Максимальная ставка 22%: KPI 80 + рейтинг 5 + стаж 6")
    void maxRateCombination() {
        assertEquals(0.22, policy.rateFor(80, 5, 6), 0.0001);
        assertEquals(0.22, policy.maxRate(), 0.0001);
    }

    @Test
    @DisplayName("Ограничение варианта 6: премия не более 35% оклада")
    void capLimitsBonus() {
        assertAll(
            () -> assertEquals(35_000.0, policy.capBonus(100_000, 50_000), 0.0001),
            () -> assertEquals(35_000.0, policy.capBonus(100_000, 35_000), 0.0001),
            () -> assertEquals(5_000.0, policy.capBonus(100_000, 5_000), 0.0001)
        );
    }

    @Test
    @DisplayName("Некорректный лимит премии (0, больше 1, NaN) отклоняется")
    void invalidCapIsRejected() {
        assertAll(
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0)).reason()),
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 1.5)).reason()),
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, Double.NaN)).reason())
        );
    }

    @Test
    @DisplayName("Некорректные ставки и пороги политики отклоняются")
    void invalidRatesAreRejected() {
        assertAll(
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(80, -0.01, 0.15, 5, 0.05, 5, 0.02, 0.35)).reason()),
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(80, 0.20, 0.15, 5, 0.05, 5, 0.02, 0.35)).reason()),
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(120, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.35)).reason()),
            () -> assertEquals(BonusValidationException.Reason.POLICY_INVALID,
                assertThrows(BonusValidationException.class,
                    () -> new BonusPolicy(80, 0.05, 0.15, 6, 0.05, 5, 0.02, 0.35)).reason())
        );
    }

    @Test
    @DisplayName("Политика с уменьшенным лимитом 10% допустима")
    void tighterCapIsAllowed() {
        BonusPolicy tight = new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.10);
        assertEquals(10_000.0, tight.capBonus(100_000, 22_000), 0.0001);
    }
}
