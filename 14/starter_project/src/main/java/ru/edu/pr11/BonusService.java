package ru.edu.pr11;

import java.util.ArrayList;
import java.util.List;

/**
 * Координатор сценариев: считает премию и возвращает результат вместе
 * со ставкой и признаком срабатывания ограничения.
 */
public class BonusService {

    private final BonusCalculator calculator;

    public BonusService() {
        this(new BonusCalculator());
    }

    public BonusService(BonusCalculator calculator) {
        if (calculator == null) {
            throw new BonusValidationException(BonusValidationException.Reason.POLICY_INVALID,
                "Калькулятор премии не задан");
        }
        this.calculator = calculator;
    }

    public BonusPolicy policy() {
        return calculator.policy();
    }

    public BonusResult calculate(EmployeePerformance performance) {
        if (performance == null) {
            throw new BonusValidationException(BonusValidationException.Reason.EMPTY_VALUE,
                "Данные сотрудника не заданы");
        }
        double rate = calculator.rateFor(performance);
        double rawBonus = performance.salary() * rate;
        double cappedBonus = calculator.policy().capBonus(performance.salary(), rawBonus);
        boolean capped = cappedBonus + 1e-9 < rawBonus;
        return new BonusResult(performance, rate, BonusCalculator.round(cappedBonus), capped);
    }

    /** Пакетный расчёт сохраняет порядок входного списка. */
    public List<BonusResult> calculateAll(List<EmployeePerformance> performances) {
        if (performances == null) {
            throw new BonusValidationException(BonusValidationException.Reason.EMPTY_VALUE,
                "Список сотрудников не задан");
        }
        List<BonusResult> results = new ArrayList<>(performances.size());
        for (EmployeePerformance performance : performances) {
            results.add(calculate(performance));
        }
        return results;
    }

    public double totalBonus(List<EmployeePerformance> performances) {
        return BonusCalculator.round(calculateAll(performances).stream()
            .mapToDouble(BonusResult::bonus)
            .sum());
    }
}
