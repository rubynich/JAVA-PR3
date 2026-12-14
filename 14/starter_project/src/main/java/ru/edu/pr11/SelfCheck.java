package ru.edu.pr11;

/**
 * Самая простая модель расчёта: без внешних зависимостей, поэтому
 * SelfCheck запускается обычным javac, а JUnit-тесты — через Maven.
 */
public final class SelfCheck {

    private static int passed;
    private static int failed;

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out),
            true, java.nio.charset.StandardCharsets.UTF_8));

        BonusPolicy policy = BonusPolicy.variant6();
        BonusCalculator calculator = new BonusCalculator(policy);

        System.out.println("Проверка проекта: практическая работа 14, вариант " + BonusPolicy.VARIANT);
        System.out.println("Политика: " + policy);
        System.out.println();

        check("Типовой случай: KPI 50, рейтинг 3, стаж 2 → 5%",
            calculator.rateFor(perf(100000, 50, 3, 2)) == 0.05);
        check("Нижняя граница KPI 79.99 → 5%",
            calculator.rateFor(perf(100000, 79.99, 4, 2)) == 0.05);
        check("Верхняя граница KPI 80.00 → 15% (граница включена)",
            calculator.rateFor(perf(100000, 80.00, 4, 2)) == 0.15);
        check("KPI 100 → 15%",
            calculator.rateFor(perf(100000, 100, 4, 2)) == 0.15);
        check("Рейтинг 5 добавляет 5%",
            calculator.rateFor(perf(100000, 50, 5, 2)) == 0.10);
        check("Рейтинг 4 не добавляет надбавку",
            calculator.rateFor(perf(100000, 50, 4, 2)) == 0.05);
        check("Стаж 5 лет надбавку не даёт",
            calculator.rateFor(perf(100000, 50, 3, 5)) == 0.05);
        check("Стаж 6 лет даёт +2%",
            calculator.rateFor(perf(100000, 50, 3, 6)) == 0.07);
        check("Максимальная ставка 22% (KPI 80, рейтинг 5, стаж 6)",
            calculator.rateFor(perf(100000, 80, 5, 6)) == 0.22);

        check("Премия 100000 × 5% = 5000",
            calculator.calculate(perf(100000, 50, 3, 2)) == 5000.0);
        check("Премия 100000 × 15% = 15000",
            calculator.calculate(perf(100000, 80, 4, 2)) == 15000.0);
        check("Премия 100000 × 22% = 22000",
            calculator.calculate(perf(100000, 80, 5, 6)) == 22000.0);
        check("Округление до копеек: 33333.33 × 15% = 5000.00",
            calculator.calculate(perf(33333.33, 80, 4, 2)) == 5000.0);

        check("Вариант 6: ограничение премии 35% оклада",
            policy.maxBonusShare() == 0.35);
        check("При действующих ставках (22%) ограничение не срабатывает",
            calculator.calculate(perf(100000, 80, 5, 6)) == 22000.0);
        check("Ограничение срабатывает при уменьшении лимита до 10%",
            new BonusCalculator(new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.10))
                .calculate(perf(100000, 80, 5, 6)) == 10000.0);
        check("capBonus не увеличивает премию: 5% остаётся 5%",
            policy.capBonus(100000, 5000) == 5000.0);

        check("Отрицательный оклад отклоняется",
            fails(() -> new EmployeePerformance(-1, 80, 4, 2),
                BonusValidationException.Reason.SALARY_INVALID));
        check("KPI -1 отклоняется",
            fails(() -> new EmployeePerformance(100000, -1, 4, 2),
                BonusValidationException.Reason.KPI_INVALID));
        check("KPI 100.01 отклоняется",
            fails(() -> new EmployeePerformance(100000, 100.01, 4, 2),
                BonusValidationException.Reason.KPI_INVALID));
        check("Рейтинг 0 отклоняется",
            fails(() -> new EmployeePerformance(100000, 80, 0, 2),
                BonusValidationException.Reason.RATING_INVALID));
        check("Рейтинг 6 отклоняется",
            fails(() -> new EmployeePerformance(100000, 80, 6, 2),
                BonusValidationException.Reason.RATING_INVALID));
        check("Отрицательный стаж отклоняется",
            fails(() -> new EmployeePerformance(100000, 80, 4, -1),
                BonusValidationException.Reason.YEARS_INVALID));
        check("NaN в окладе отклоняется",
            fails(() -> new EmployeePerformance(Double.NaN, 80, 4, 2),
                BonusValidationException.Reason.SALARY_INVALID));
        check("null вместо данных отклоняется",
            fails(() -> calculator.calculate(null),
                BonusValidationException.Reason.EMPTY_VALUE));
        check("Некорректная политика (лимит 0) отклоняется",
            fails(() -> new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0),
                BonusValidationException.Reason.POLICY_INVALID));

        BonusService service = new BonusService(calculator);
        BonusResult result = service.calculate(perf(100000, 80, 5, 6));
        check("Сервис возвращает ставку 22% и премию 22000",
            result.rate() == 0.22 && result.bonus() == 22000.0);
        check("Сервис помечает срабатывание ограничения",
            new BonusService(new BonusCalculator(
                new BonusPolicy(80, 0.05, 0.15, 5, 0.05, 5, 0.02, 0.10)))
                .calculate(perf(100000, 80, 5, 6)).capped());
        check("Пакетный расчёт сохраняет порядок",
            service.calculateAll(java.util.List.of(perf(100000, 50, 3, 2), perf(100000, 80, 4, 2)))
                .stream().map(BonusResult::bonus).toList()
                .equals(java.util.List.of(5000.0, 15000.0)));
        check("Сумма премий 5000 + 15000 = 20000",
            service.totalBonus(java.util.List.of(perf(100000, 50, 3, 2), perf(100000, 80, 4, 2)))
                == 20000.0);

        CsvEmployeeReader reader = new CsvEmployeeReader();
        java.nio.file.Path file = java.nio.file.Path.of("data", "sample.csv");
        CsvLoadReport report = reader.load(file);
        check("CSV: принято 7 корректных строк (получено " + report.accepted() + ")",
            report.accepted() == 7);
        check("CSV: 4 ошибочные строки попали в отчёт",
            report.rejected() == 4);
        check("CSV: пустое значение salary распознано",
            report.errors().stream().anyMatch(error -> error.contains("salary")));
        check("CSV: нечисловое значение kpi распознано",
            report.errors().stream().anyMatch(error -> error.contains("kpi")));
        check("CSV: рейтинг вне диапазона распознан",
            report.errors().stream().anyMatch(error -> error.contains("Рейтинг")));
        check("CSV: отрицательный KPI отклонён предметным правилом",
            report.errors().stream().anyMatch(error -> error.contains("KPI")));
        check("CSV: строгий режим падает на первой ошибке с номером строки",
            strictFails(reader, file));
        check("CSV: отсутствующий файл — контролируемая ошибка",
            failsFile(reader));

        System.out.println();
        System.out.println("Итог: " + passed + " успешно, " + failed + " ошибок");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static EmployeePerformance perf(double salary, double kpi, int rating, int years) {
        return new EmployeePerformance(salary, kpi, rating, years);
    }

    private static boolean fails(Runnable action, BonusValidationException.Reason expected) {
        try {
            action.run();
            return false;
        } catch (BonusValidationException error) {
            return error.reason() == expected;
        }
    }

    private static boolean strictFails(CsvEmployeeReader reader, java.nio.file.Path file) {
        try {
            reader.read(file);
            return false;
        } catch (CsvParseException error) {
            return error.lineNumber() > 1;
        } catch (Exception error) {
            return false;
        }
    }

    private static boolean failsFile(CsvEmployeeReader reader) {
        try {
            reader.load(java.nio.file.Path.of("data", "no-such-file.csv"));
            return false;
        } catch (CsvParseException error) {
            return true;
        } catch (Exception error) {
            return false;
        }
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS " + name);
        } else {
            failed++;
            System.out.println("FAIL " + name);
        }
    }
}
