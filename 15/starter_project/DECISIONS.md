# DECISIONS.md — принципиальные решения (ПР15, вариант 6)

## Решение 1. Strategy + фабрика-реестр + DI через конструктор вместо `switch` и `instanceof`

**Что сделано.** Введён интерфейс `NotificationChannel` с операциями
`supports(NotificationRequest)` и `send(NotificationRequest)`. Конкретные
каналы (`EmailChannel`, `SmsChannel`, `InternalChannel`) сами проверяют адресата
по своему шаблону. `ChannelFactory` хранит `EnumMap<ChannelType, Supplier<...>>`
и только создаёт канал по типу, ничего не отправляя. `NotificationService`
получает фабрику и политику резерва через конструктор и работает только с
интерфейсом; ни `instanceof`, ни `switch` по типам в коде нет.

**Почему.** Исходный `switch (type)` связывал сервис с конкретными классами:
новый канал требовал правки сервиса, проверка адресата была оторвана от канала,
а подменить канал в тесте было нельзя. После переработки выбор реализации
сосредоточен в одном месте (`ChannelFactory`), а сервис зависит от абстракции,
поэтому тестируется через подмену поставщика в фабрике
(`ChannelFactoryTest.registrationCanBeOverriddenForTests`,
`NotificationServiceTest.serviceDependsOnlyOnChannelInterface`). Добавление
`PushChannel` не потребовало изменений ни в одном существующем канале, ни в
фабрике, ни в сервисе — только новый класс и одна строка
`factory.register(ChannelType.PUSH, PushChannel::new)` в точке сборки
(`Demo`/тестах). Регистрация через `Supplier` выбрана вместо наследования
фабрики, потому что для учебного объёма это проще и позволяет переопределять
канал в тестах без создания новых классов.

**Как проверено.** `ChannelValidationTest` (28 проверок, параметризованные
наборы корректных и некорректных адресов), `ChannelFactoryTest` (8 проверок),
`NotificationServiceTest` (13 проверок), `SelfCheck` (65 проверок).

## Решение 2. Правило варианта 6 полностью сосредоточено в `FallbackPolicy`

**Что сделано.** Порог `MAX_FALLBACK_MESSAGE_LENGTH = 35`, резервный канал
`FALLBACK_TYPE = INTERNAL`, служебный адресат `FALLBACK_RECIPIENT = "u-000"`,
решение `allows(request, primaryResult)` и формирование резервного запроса
`fallbackRequest(original)` находятся в одном классе `FallbackPolicy`. Сервис
лишь спрашивает политику после отказа основного канала и вызывает резервный
канал через ту же фабрику и тот же интерфейс. Лимит можно передать в конструктор
(`new FallbackPolicy(10)`), отрицательное значение отклоняется.

**Почему.** Требование варианта — локальное изменение одного правила. При таком
размещении смена порога (35 → другое значение), замена резервного канала или
адресата затрагивает только `FallbackPolicy` и ожидания тестов; каналы, сервис,
фабрика и CSV-читатель не переписываются. В политике намеренно нет ни одного
`switch`/`instanceof`: резервный канал — это данные (`ChannelType`), а не ветка
кода. Решение «не дублировать сообщения длиннее 35 символов» объясняется в
одном месте: длинный текст не пересылается во внутренний журнал, возвращается
исходный отказ.

**Как проверено.** `FallbackPolicyTest.lengthBoundaryIsInclusive` (35 — резерв
разрешён, 36 — нет), `FallbackPolicyTest.limitIsConfigurable` (лимит 10: 10
разрешено, 11 — нет), `NotificationServiceTest.fallbackLengthBoundary`,
`NotificationServiceTest.customPolicyIsInjected`,
`NotificationServiceTest.longFailedMessageIsNotDuplicated`,
`NotificationServiceTest.shortFailedMessageIsSentToFallback`,
`SelfCheck` (граница 35/36 и сценарий `bad-address`).
