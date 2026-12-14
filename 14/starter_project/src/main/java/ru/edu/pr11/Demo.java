package ru.edu.pr11;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Демонстрационный сценарий: загрузка CSV, расчёт премий, показ
 * ограничения варианта 6. Предметных правил здесь нет.
 */
public final class Demo {

    private Demo() {
    }

    public static void main(String[] args) throws IOException {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out),
            true, java.nio.charset.StandardCharsets.UTF_8));

        Path file = Path.of(args.length > 0 ? args[0] : "data/sample.csv");
        BonusService service = new BonusService();
        BonusPolicy policy = service.policy();

        System.out.println("== Практическая работа 14. Расчёт премии, вариант "
            + BonusPolicy.VARIANT + " ==");
        System.out.println("Правила: " + policy);
        System.out.println();

        CsvEmployeeReader reader = new CsvEmployeeReader();
        CsvLoadReport report = reader.load(file);
        System.out.println("Загрузка " + file + ": принято " + report.accepted()
            + ", отклонено " + report.rejected());
        report.errors().forEach(error -> System.out.println("  отказ: " + error));
        System.out.println();

        System.out.println("Расчёт премий:");
        List<BonusResult> results = service.calculateAll(report.rows());
        results.forEach(result -> System.out.println("  " + result));
        System.out.println("Итого премий: %.2f".formatted(service.totalBonus(report.rows())));
        System.out.println();

        System.out.println("Ограничение варианта 6: премия ≤ "
            + Math.round(policy.maxBonusShare() * 100) + "% оклада.");
        System.out.println("Максимальная ставка по правилам: "
            + Math.round(policy.maxRate() * 100) + "%, поэтому на обычных данных "
            + "ограничение не срабатывает и работает как предохранитель.");
        System.out.println("Если лимит уменьшить до 10% (локальное изменение правила):");
        BonusService strict = new BonusService(new BonusCalculator(
            new BonusPolicy(policy.kpiThreshold(), policy.lowRate(), policy.highRate(),
                policy.topRating(), policy.ratingBonus(), policy.experienceYears(),
                policy.experienceBonus(), 0.10)));
        strict.calculateAll(report.rows()).stream()
            .filter(BonusResult::capped)
            .forEach(result -> System.out.println("  " + result));
    }
}
