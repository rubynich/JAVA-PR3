package ru.edu.pr11;

/**
 * Расчёт премии по правилам {@link BonusPolicy}.
 *
 * Исправления относительно исходного кода:
 * 1) отрицательный оклад больше не превращается в премию 0, а отклоняется
 *    ещё в {@link EmployeePerformance};
 * 2) граница 80.00 входит в повышенную ставку (было строгое {@code > 80});
 * 3) добавлено ограничение варианта 6 — премия не более 35% оклада;
 * 4) результат округляется до копеек, чтобы денежные значения сравнивались
 *    в тестах без погрешности double.
 */
public class BonusCalculator {

    private final BonusPolicy policy;

    public BonusCalculator() {
        this(BonusPolicy.variant6());
    }

    public BonusCalculator(BonusPolicy policy) {
        if (policy == null) {
            throw new BonusValidationException(BonusValidationException.Reason.POLICY_INVALID,
                "Политика премии не задана");
        }
        this.policy = policy;
    }

    public BonusPolicy policy() {
        return policy;
    }

    /** Ставка премии для сотрудника (без ограничения и округления). */
    public double rateFor(EmployeePerformance performance) {
        require(performance);
        return policy.rateFor(performance.kpiPercent(), performance.rating(), performance.years());
    }

    /** Итоговая премия: оклад × ставка, но не более 35% оклада. */
    public double calculate(EmployeePerformance performance) {
        require(performance);
        double rawBonus = performance.salary() * rateFor(performance);
        return round(policy.capBonus(performance.salary(), rawBonus));
    }

    static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static void require(EmployeePerformance performance) {
        if (performance == null) {
            throw new BonusValidationException(BonusValidationException.Reason.EMPTY_VALUE,
                "Данные сотрудника не заданы");
        }
    }
}
