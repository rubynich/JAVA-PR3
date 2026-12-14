package ru.edu.pr11;

/**
 * Единственное место, где хранятся ставки и пороги премии.
 *
 * Вариант 6 добавляет ограничение максимальной премии: премия не может
 * превышать 35% оклада. Значение живёт в {@link #MAX_BONUS_SHARE} и
 * применяется только в {@link #capBonus(double, double)}, поэтому
 * изменение варианта не затрагивает расчёт ставки.
 */
public final class BonusPolicy {

    /** Номер варианта индивидуальной части. */
    public static final int VARIANT = 6;

    /** Граница KPI: 80.00 уже относится к повышенной ставке. */
    public static final double KPI_THRESHOLD = 80.0;

    /** Ставка при KPI ниже границы. */
    public static final double LOW_RATE = 0.05;

    /** Ставка при KPI на границе и выше. */
    public static final double HIGH_RATE = 0.15;

    /** Рейтинг, дающий дополнительный коэффициент. */
    public static final int TOP_RATING = 5;

    /** Надбавка за максимальный рейтинг. */
    public static final double RATING_BONUS = 0.05;

    /** Стаж, свыше которого начисляется надбавка. */
    public static final int EXPERIENCE_YEARS = 5;

    /** Надбавка за стаж. */
    public static final double EXPERIENCE_BONUS = 0.02;

    /** Вариант 6: премия не более 35% оклада. */
    public static final double MAX_BONUS_SHARE = 0.35;

    private final double kpiThreshold;
    private final double lowRate;
    private final double highRate;
    private final int topRating;
    private final double ratingBonus;
    private final int experienceYears;
    private final double experienceBonus;
    private final double maxBonusShare;

    public BonusPolicy(double kpiThreshold, double lowRate, double highRate, int topRating,
                       double ratingBonus, int experienceYears, double experienceBonus,
                       double maxBonusShare) {
        requireFinite(kpiThreshold, "Граница KPI");
        requireFinite(lowRate, "Базовая ставка");
        requireFinite(highRate, "Повышенная ставка");
        requireFinite(ratingBonus, "Надбавка за рейтинг");
        requireFinite(experienceBonus, "Надбавка за стаж");
        requireFinite(maxBonusShare, "Ограничение премии");
        if (kpiThreshold < EmployeePerformance.MIN_KPI || kpiThreshold > EmployeePerformance.MAX_KPI) {
            throw policyError("Граница KPI вне диапазона 0..100: " + kpiThreshold);
        }
        if (lowRate < 0 || highRate < 0 || ratingBonus < 0 || experienceBonus < 0) {
            throw policyError("Ставки и надбавки не могут быть отрицательными");
        }
        if (highRate < lowRate) {
            throw policyError("Повышенная ставка меньше базовой");
        }
        if (topRating < EmployeePerformance.MIN_RATING || topRating > EmployeePerformance.MAX_RATING) {
            throw policyError("Рейтинг для надбавки вне диапазона 1..5: " + topRating);
        }
        if (experienceYears < 0) {
            throw policyError("Порог стажа не может быть отрицательным");
        }
        if (maxBonusShare <= 0 || maxBonusShare > 1) {
            throw policyError("Ограничение премии должно быть в долях оклада (0..1]: " + maxBonusShare);
        }
        this.kpiThreshold = kpiThreshold;
        this.lowRate = lowRate;
        this.highRate = highRate;
        this.topRating = topRating;
        this.ratingBonus = ratingBonus;
        this.experienceYears = experienceYears;
        this.experienceBonus = experienceBonus;
        this.maxBonusShare = maxBonusShare;
    }

    /** Политика работы: 80%, 5%/15%, рейтинг 5, стаж больше 5 лет, премия ≤ 35%. */
    public static BonusPolicy variant6() {
        return new BonusPolicy(KPI_THRESHOLD, LOW_RATE, HIGH_RATE, TOP_RATING,
            RATING_BONUS, EXPERIENCE_YEARS, EXPERIENCE_BONUS, MAX_BONUS_SHARE);
    }

    /**
     * Ставка премии: граница KPI включена в повышенную ставку
     * (80.00 → 15%, 79.99 → 5%), затем добавляются надбавки.
     */
    public double rateFor(double kpiPercent, int rating, int years) {
        double rate = kpiPercent >= kpiThreshold ? highRate : lowRate;
        if (rating == topRating) {
            rate += ratingBonus;
        }
        if (years > experienceYears) {
            rate += experienceBonus;
        }
        return rate;
    }

    /** Максимальная премия по варианту 6: не более 35% оклада. */
    public double capBonus(double salary, double rawBonus) {
        return Math.min(rawBonus, salary * maxBonusShare);
    }

    /** Теоретический максимум ставки при действующих правилах. */
    public double maxRate() {
        return highRate + ratingBonus + experienceBonus;
    }

    public double kpiThreshold() {
        return kpiThreshold;
    }

    public double lowRate() {
        return lowRate;
    }

    public double highRate() {
        return highRate;
    }

    public int topRating() {
        return topRating;
    }

    public double ratingBonus() {
        return ratingBonus;
    }

    public int experienceYears() {
        return experienceYears;
    }

    public double experienceBonus() {
        return experienceBonus;
    }

    public double maxBonusShare() {
        return maxBonusShare;
    }

    private static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw policyError(name + " должно быть конечным числом: " + value);
        }
    }

    private static BonusValidationException policyError(String message) {
        return new BonusValidationException(BonusValidationException.Reason.POLICY_INVALID, message);
    }

    @Override
    public String toString() {
        return "BonusPolicy{kpi>=%.2f: %.0f%%/%.0f%%, rating=%d:+%.0f%%, years>%d:+%.0f%%, max=%.0f%%, variant=%d}"
            .formatted(kpiThreshold, lowRate * 100, highRate * 100, topRating,
                ratingBonus * 100, experienceYears, experienceBonus * 100,
                maxBonusShare * 100, VARIANT);
    }
}
