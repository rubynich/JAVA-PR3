package ru.edu.pr11;

/**
 * Входные данные сотрудника для расчёта премии.
 *
 * Запись сама проверяет допустимость значений: некорректный объект
 * невозможно создать, поэтому дефект исходного кода «salary < 0 → вернуть 0»
 * устранён на уровне модели, а не спрятан внутри расчёта.
 */
public record EmployeePerformance(double salary, double kpiPercent, int rating, int years) {

    public static final double MIN_KPI = 0.0;
    public static final double MAX_KPI = 100.0;
    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    public EmployeePerformance {
        if (!Double.isFinite(salary) || salary < 0) {
            throw new BonusValidationException(BonusValidationException.Reason.SALARY_INVALID,
                "Оклад должен быть конечным неотрицательным числом: " + salary);
        }
        if (!Double.isFinite(kpiPercent) || kpiPercent < MIN_KPI || kpiPercent > MAX_KPI) {
            throw new BonusValidationException(BonusValidationException.Reason.KPI_INVALID,
                "KPI должен быть в диапазоне 0..100: " + kpiPercent);
        }
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new BonusValidationException(BonusValidationException.Reason.RATING_INVALID,
                "Рейтинг должен быть в диапазоне 1..5: " + rating);
        }
        if (years < 0) {
            throw new BonusValidationException(BonusValidationException.Reason.YEARS_INVALID,
                "Стаж не может быть отрицательным: " + years);
        }
    }

    public boolean topRating() {
        return rating == MAX_RATING;
    }

    public boolean experienced(int thresholdYears) {
        return years > thresholdYears;
    }
}
