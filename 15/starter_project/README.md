# Практическая работа 15. Модуль уведомлений

Базовые паттерны проектирования на прикладной задаче: **Strategy + упрощённый
Factory Method + DI через конструктор**. Вариант **6** — политика резервного
канала, порог 35 символов.

Пакет `ru.edu.pr12` сохранён как в каркасе.

## Что сделано

| Требование работы | Где реализовано |
|---|---|
| `NotificationChannel` содержит операцию `send` | `NotificationChannel` (`+ send`, `+ supports`) |
| Каждый канал сам проверяет адресата | `EmailChannel`, `SmsChannel`, `InternalChannel`, `PushChannel` |
| Сервис не знает деталей отправки | `NotificationService` работает только с интерфейсом |
| Новый канал без правки существующих | `PushChannel` + `ChannelFactory.register(...)` в точке сборки |
| Фабрика не отправляет сообщения | `ChannelFactory` только создаёт канал по `ChannelType` |
| DI через конструктор | `NotificationService(ChannelFactory[, FallbackPolicy])` |
| Нет `instanceof` и `switch` по типам | выбор канала — `EnumMap` внутри фабрики |
| Вариант 6: резервный канал, 35 | `FallbackPolicy` |

## Структура

```
src/main/java/ru/edu/pr12/
  ChannelType.java                     типы каналов
  NotificationChannel.java             интерфейс-стратегия + регулярные выражения адресов
  EmailChannel.java  SmsChannel.java
  InternalChannel.java  PushChannel.java
  ChannelFactory.java                  реестр ChannelType -> Supplier<NotificationChannel>
  FallbackPolicy.java                  правило варианта 6 (порог 35, INTERNAL, u-000)
  NotificationService.java             координация: проверка -> канал -> резерв
  NotificationRequest.java             запись запроса и общая валидация
  NotificationResult.java              запись результата (success, details)
  NotificationValidationException.java ошибки конфигурации с причиной
  CsvNotificationReader.java           мягкое и строгое чтение CSV
  CsvLoadReport.java                   принятые строки + список ошибок
  CsvParseException.java               ошибка строки CSV с номером
  SelfCheck.java                       консольная самопроверка (65 проверок)
  Demo.java                            демонстрация и точка сборки
src/test/java/ru/edu/pr12/             5 классов JUnit 5, 68 проверок
data/sample.csv                        6 корректных + 5 ошибочных строк
```

## Запуск

```bat
run_selfcheck.bat     :: компиляция в out\ и SelfCheck, ожидается 65 успешно
run_demo.bat          :: демонстрация на data\sample.csv
```

Maven и JUnit 5:

```bat
mvn test              :: 68 тестов
```

Linux/macOS: `./run_selfcheck.sh`.

## Ожидаемые результаты

* `sample.csv`: принято **6**, отклонено **5** (строки 8–12 с причинами).
* Демонстрация: успешно **5**, отказов **1**, из них через резерв **1**.
* `SelfCheck`: **65 успешно, 0 ошибок**.
* `mvn test`: **68 тестов**, 0 падений.

## Вариант 6 — правило резерва

Если основной канал вернул `success = false` и длина сообщения **не больше 35
символов**, `NotificationService` повторяет отправку в `INTERNAL` на служебный
адрес `u-000` и возвращает успешный результат с пометкой о резерве. Сообщение
длиной 36 и более символов в резерв не дублируется — возвращается исходный
отказ.

Все параметры правила собраны в `FallbackPolicy`:

```java
public static final int MAX_FALLBACK_MESSAGE_LENGTH = 35;
public static final ChannelType FALLBACK_TYPE = ChannelType.INTERNAL;
public static final String FALLBACK_RECIPIENT = "u-000";
```

Смена порога (например, 35 → 10) выполняется одной константой или передачей
другого лимита в `new FallbackPolicy(10)`; сервис, каналы, фабрика и чтение CSV
не меняются.

## Как добавить новый канал

1. Создать класс, реализующий `NotificationChannel` (своя проверка адресата в
   `supports`, отправка в `send`).
2. В точке сборки приложения выполнить
   `factory.register(ChannelType.NEW_TYPE, NewChannel::new)`.

Существующие каналы, `ChannelFactory` и `NotificationService` при этом не
редактируются. Так в проекте добавлен `PushChannel` (в `ChannelFactory` по
умолчанию зарегистрированы только `EMAIL`, `SMS`, `INTERNAL`, а `PUSH`
включается в `Demo` и тестах).

## Обработка ошибок

* Ошибки входных данных (пустой адресат, пустое или слишком длинное сообщение,
  неверный формат адреса) возвращаются как `NotificationResult(success = false)`
  с понятным текстом — программа не падает.
* Ошибки конфигурации (неизвестный тип канала, `null` в конструкторе, поставщик
  вернул `null`) выбрасываются как `NotificationValidationException` с `Reason`;
  `NotificationService.notify` перехватывает их и тоже возвращает отказ.
* `CsvNotificationReader.load` собирает ошибки строк в `CsvLoadReport`,
  `read` останавливается на первой ошибке с номером строки.
