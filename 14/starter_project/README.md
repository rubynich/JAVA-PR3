# Практическая работа №14. Автоматические тесты, Maven и проверка граничных условий

Вариант 6 — ограничение максимальной премии 35% оклада.

## Что реализовано

- Maven-проект: `pom.xml`, `src/main/java`, `src/test/java`, JUnit 5.13.4, surefire 3.5.4, Java 21.
- Предметные правила вынесены в `BonusPolicy`, расчёт — в `BonusCalculator`, сценарии — в `BonusService`, разбор CSV — в `CsvEmployeeReader`.
- Исправлены дефекты исходного кода: отрицательный оклад не превращается в 0, а отклоняется; граница `KPI >= 80` включена в повышенную ставку; добавлено ограничение 35%; добавлены проверки `null`.
- 61 JUnit-тест в 5 классах, включая параметризованные (`@CsvSource`, `@ValueSource`) и `assertThrows`.
- `SelfCheck` сохранён: 38 проверок, запускается без Maven.
- Activity- и Class-диаграммы лежат в родительской папке `..` (`Activity_diagram.png`, `Class_diagram.png`, `activity.dot`, `class.dot`).

## Запуск

### Тесты Maven

```bat
cd C:\Users\1\Desktop\джава\14\starter_project
mvn test
```

Ожидаемый итог: `Tests run: 61, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.

### SelfCheck без Maven

```bat
run_selfcheck.bat
```

Ожидаемый итог: `Итог: 38 успешно, 0 ошибок`.

### Демонстрация

```bat
run_demo.bat
```

Читает `data/sample.csv` (7 корректных строк и 4 ошибочных), печатает отчёт загрузки, расчёт премий и показывает срабатывание ограничения при уменьшении лимита до 10%.

## Структура

| Класс | Назначение |
|---|---|
| `BonusValidationException` | Контролируемая ошибка с кодом причины `Reason` |
| `EmployeePerformance` | Запись входных данных; проверяет оклад, KPI, рейтинг, стаж |
| `BonusPolicy` | Все ставки, пороги и лимит 35% (`capBonus`) |
| `BonusCalculator` | Ставка и премия с округлением до копеек |
| `BonusResult` | Запись результата: данные, ставка, премия, `capped` |
| `BonusService` | Одиночный и пакетный расчёт, сумма премий |
| `CsvEmployeeReader` | Загрузка CSV в строгом (`read`) и мягком (`load`) режимах |
| `CsvLoadReport` | Запись отчёта загрузки: `rows`, `errors` |
| `CsvParseException` | Ошибка разбора CSV с номером строки |
| `Demo` | Демонстрационный сценарий |
| `SelfCheck` | Консольная самопроверка на 38 условий |

## Тесты

| Файл | Проверок | Что проверяет |
|---|---|---|
| `BonusCalculatorTest` | 21 (13 тестов + 8 наборов параметризованного) | расчёт премии, границы, лимит, округление, дефекты |
| `BonusPolicyTest` | 9 | ставки, пороги, лимит 35%, некорректные политики |
| `BonusServiceTest` | 9 | ставка/премия/`capped`, порядок, сумма, `null` |
| `CsvEmployeeReaderTest` | 11 | `sample.csv` (7/4), строгий/мягкий режимы, ошибки файлов |
| `EmployeePerformanceTest` | 11 (8 тестов + 4 набора `@ValueSource`) | валидация входных данных |

Подробности — в `DECISIONS.md` и `../ОТЧЁТ.md`, формулировки для Word — в `../ОТВЕТЫ_ДЛЯ_WORD.md`.
