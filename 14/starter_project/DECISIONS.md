# DECISIONS.md — принципиальные решения (ПР14, вариант 6)

## Решение 1. Все правила премии и лимит 35% сосредоточены в `BonusPolicy`

**Что сделано.** Ставки (5% / 15%), порог KPI 80.0, надбавки за рейтинг 5 и стаж больше 5 лет, а также лимит варианта 6 (`MAX_BONUS_SHARE = 0.35`) хранятся в одном классе `BonusPolicy`. Лимит применяется в `capBonus(salary, rawBonus) = Math.min(rawBonus, salary * maxBonusShare)`. `BonusCalculator` умножает оклад на ставку и округляет результат, `BonusService` только выставляет признак `capped`.

**Почему.** Требование варианта 6 — локальное изменение одного правила. При такой структуре смена лимита (например, 35% → 10% или 25%) или порога KPI затрагивает только `BonusPolicy` и ожидания тестов; калькулятор, сервис, CSV-читатель и модель данных не переписываются. Кроме того, политика параметризуется конструктором, поэтому срабатывание ограничения можно честно проверить на лимите 10% (`22000 → 10000`, `capped = true`), хотя при штатных ставках максимум равен 22% и лимит 35% работает как предохранитель.

**Как проверено.** `BonusPolicyTest.capLimitsBonus`, `BonusPolicyTest.tighterCapIsAllowed`, `BonusCalculatorTest.capIsAppliedWhenRateExceedsLimit`, `BonusServiceTest.capIsReportedWhenPolicyLimitIsTighter`, `Demo` (вывод с лимитом 10%).

## Решение 2. Валидация входных данных — в `EmployeePerformance`, контролируемые ошибки — с кодом причины

**Что сделано.** Запись `EmployeePerformance` в компактном конструкторе отклоняет отрицательный и неконечный оклад, KPI вне 0..100, рейтинг вне 1..5 и отрицательный стаж, выбрасывая `BonusValidationException` с `Reason` (`SALARY_INVALID`, `KPI_INVALID`, `RATING_INVALID`, `YEARS_INVALID`). `BonusCalculator` и `BonusService` отдельно отклоняют `null` (`EMPTY_VALUE`), `CsvEmployeeReader` в мягком режиме складывает ошибки строк в `CsvLoadReport` с номером строки, в строгом — бросает `CsvParseException`.

**Почему.** Исходный дефект «отрицательный оклад → премия 0» маскировал ошибку данных. После переноса проверки в модель некорректный объект `EmployeePerformance` невозможно создать в принципе, поэтому ни один сценарий расчёта не может молча получить неверные данные. Код причины в исключении позволяет тестам проверять правило, не завися от текста сообщения. Мягкий режим CSV нужен, чтобы одна плохая строка не останавливала обработку остальных, а строгий — для явного отказа с указанием строки.

**Как проверено.** `EmployeePerformanceTest` (все 11 проверок), `BonusCalculatorTest.negativeSalaryIsRejectedInsteadOfZero`, `BonusCalculatorTest.nullPerformanceIsRejected`, `BonusServiceTest.null*`, `CsvEmployeeReaderTest` (11 проверок).

## Дополнительно: округление денежных результатов

`BonusCalculator.round(value) = Math.round(value * 100.0) / 100.0` — результат округляется до копеек, чтобы сравнение `double` в тестах не зависело от погрешности представления (например, `33333.33 × 15% = 5000.00`, тест `resultIsRoundedToKopecks`).
