package ru.edu.pr11;

/**
 * Результат расчёта: сколько начислено, по какой ставке и сработало ли
 * ограничение варианта 6.
 */
public record BonusResult(EmployeePerformance performance, double rate, double bonus, boolean capped) {

    public BonusResult {
        if (performance == null) {
            throw new BonusValidationException(BonusValidationException.Reason.EMPTY_VALUE,
                "Данные сотрудника не заданы");
        }
    }

    public double ratePercent() {
        return rate * 100;
    }

    @Override
    public String toString() {
        return "оклад %.2f, KPI %.2f, рейтинг %d, стаж %d → ставка %.0f%%, премия %.2f%s"
            .formatted(performance.salary(), performance.kpiPercent(), performance.rating(),
                performance.years(), ratePercent(), bonus, capped ? " (ограничено лимитом политики)" : "");
    }
}
