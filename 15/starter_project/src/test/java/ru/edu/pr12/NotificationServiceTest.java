package ru.edu.pr12;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Сервис не знает конкретных каналов: выбор идёт через фабрику, отправка —
 * через интерфейс NotificationChannel. Здесь проверяются DI, делегирование
 * и политика резервного канала варианта 6.
 */
class NotificationServiceTest {

    private final ChannelFactory factory = new ChannelFactory().register(ChannelType.PUSH, PushChannel::new);
    private final NotificationService service = new NotificationService(factory, FallbackPolicy.variant6());

    private static NotificationRequest request(ChannelType type, String recipient, String message) {
        return new NotificationRequest(type, recipient, message);
    }

    @Test
    @DisplayName("Типовые запросы всех четырёх каналов успешны и не используют резерв")
    void typicalRequestsSucceedWithoutFallback() {
        NotificationResult email = service.notify(request(ChannelType.EMAIL, "user@example.com", "Meeting moved"));
        NotificationResult sms = service.notify(request(ChannelType.SMS, "+79990000000", "Code 1234"));
        NotificationResult internal = service.notify(request(ChannelType.INTERNAL, "u-100", "Task updated"));
        NotificationResult push = service.notify(request(ChannelType.PUSH, "dev-abc123", "Build finished"));

        assertAll(
            () -> assertTrue(email.success()),
            () -> assertTrue(email.details().contains("EMAIL")),
            () -> assertFalse(email.details().contains("резерв")),
            () -> assertTrue(sms.success()),
            () -> assertTrue(internal.success()),
            () -> assertTrue(push.success()),
            () -> assertTrue(push.details().contains("PUSH"))
        );
    }

    @Test
    @DisplayName("Вариант 6: отказ основного канала + короткое сообщение → успешный резерв INTERNAL u-000")
    void shortFailedMessageIsSentToFallback() {
        NotificationResult result = service.notify(
            request(ChannelType.EMAIL, "bad-address", "Short notice"));

        assertAll(
            () -> assertTrue(result.success()),
            () -> assertTrue(result.details().contains("EMAIL")),
            () -> assertTrue(result.details().contains("резерв")),
            () -> assertTrue(result.details().contains("u-000")),
            () -> assertTrue(result.details().contains("INTERNAL"))
        );
    }

    @Test
    @DisplayName("Вариант 6: граница длины — 35 символов резерв есть, 36 — резерва нет")
    void fallbackLengthBoundary() {
        NotificationResult atLimit = service.notify(request(ChannelType.SMS, "+7999", "x".repeat(35)));
        NotificationResult aboveLimit = service.notify(request(ChannelType.SMS, "+7999", "x".repeat(36)));

        assertAll(
            () -> assertTrue(atLimit.success()),
            () -> assertTrue(atLimit.details().contains("резерв")),
            () -> assertFalse(aboveLimit.success()),
            () -> assertFalse(aboveLimit.details().contains("резерв")),
            () -> assertTrue(aboveLimit.details().contains("SMS"))
        );
    }

    @Test
    @DisplayName("Вариант 6: длинное сообщение (63) при отказе не дублируется в резерв")
    void longFailedMessageIsNotDuplicated() {
        String longMessage = "This message is deliberately longer than thirty-five characters";

        NotificationResult result = service.notify(request(ChannelType.EMAIL, "bad-address", longMessage));

        assertAll(
            () -> assertEquals(63, longMessage.length()),
            () -> assertFalse(result.success()),
            () -> assertFalse(result.details().contains("резерв")),
            () -> assertTrue(result.details().contains("EMAIL"))
        );
    }

    @Test
    @DisplayName("Успешный основной канал не вызывает резервный канал ни разу")
    void successfulPrimaryDoesNotCallFallback() {
        AtomicInteger fallbackCalls = new AtomicInteger();
        ChannelFactory counting = new ChannelFactory();
        counting.register(ChannelType.EMAIL, () -> fakeChannel(true, "основной доставлен"));
        counting.register(ChannelType.INTERNAL, () -> new NotificationChannel() {
            @Override
            public boolean supports(NotificationRequest request) {
                return true;
            }

            @Override
            public NotificationResult send(NotificationRequest request) {
                fallbackCalls.incrementAndGet();
                return NotificationResult.ok("резерв");
            }
        });
        NotificationService countingService = new NotificationService(counting);

        NotificationResult result = countingService.notify(request(ChannelType.EMAIL, "user@example.com", "Hi"));

        assertAll(
            () -> assertTrue(result.success()),
            () -> assertEquals("основной доставлен", result.details()),
            () -> assertEquals(0, fallbackCalls.get())
        );
    }

    @Test
    @DisplayName("Сервис тестируется через интерфейс: подменённый канал определяет результат")
    void serviceDependsOnlyOnChannelInterface() {
        ChannelFactory fakeFactory = new ChannelFactory();
        fakeFactory.register(ChannelType.EMAIL, () -> fakeChannel(true, "fake-channel"));
        NotificationService fakeService = new NotificationService(fakeFactory);

        NotificationResult result = fakeService.notify(request(ChannelType.EMAIL, "user@example.com", "Test"));

        assertAll(
            () -> assertTrue(result.success()),
            () -> assertEquals("fake-channel", result.details())
        );
    }

    @Test
    @DisplayName("Если резервный канал сломан, сервис возвращает отказ с пояснением, а не исключение")
    void brokenFallbackChannelIsReported() {
        ChannelFactory broken = new ChannelFactory();
        broken.register(ChannelType.INTERNAL, () -> null);
        NotificationService brokenService = new NotificationService(broken);

        NotificationResult result = brokenService.notify(request(ChannelType.EMAIL, "bad-address", "Short"));

        assertAll(
            () -> assertFalse(result.success()),
            () -> assertTrue(result.details().contains("резерв недоступен"))
        );
    }

    @Test
    @DisplayName("Незарегистрированный канал возвращает предсказуемый отказ")
    void unregisteredChannelReturnsFailure() {
        NotificationService fresh = new NotificationService(new ChannelFactory());

        NotificationResult result = fresh.notify(request(ChannelType.PUSH, "dev-abc123", "Build finished"));

        assertAll(
            () -> assertFalse(result.success()),
            () -> assertTrue(result.details().contains("не зарегистрирован"))
        );
    }

    @Test
    @DisplayName("Общие ошибки запроса отклоняются до выбора канала")
    void invalidCommonDataReturnsFailure() {
        assertAll(
            () -> assertFalse(service.notify(null).success()),
            () -> assertTrue(service.notify(null).details().contains("не задан")),
            () -> assertTrue(service.notify(request(null, "user@example.com", "Hi")).details().contains("тип канала")),
            () -> assertTrue(service.notify(request(ChannelType.EMAIL, "  ", "Hi")).details().contains("адресат")),
            () -> assertTrue(service.notify(request(ChannelType.EMAIL, "user@example.com", " ")).details().contains("сообщение")),
            () -> assertTrue(service.notify(request(ChannelType.EMAIL, "user@example.com", "x".repeat(501)))
                .details().contains("длиннее"))
        );
    }

    @Test
    @DisplayName("null-фабрика и null-политика отклоняются с CONFIGURATION_INVALID")
    void nullDependenciesAreRejected() {
        assertAll(
            () -> assertEquals(NotificationValidationException.Reason.CONFIGURATION_INVALID,
                assertThrows(NotificationValidationException.class, () -> new NotificationService(null)).reason()),
            () -> assertEquals(NotificationValidationException.Reason.CONFIGURATION_INVALID,
                assertThrows(NotificationValidationException.class,
                    () -> new NotificationService(factory, null)).reason())
        );
    }

    @Test
    @DisplayName("Пакетная отправка сохраняет порядок и обрабатывает смесь успехов и отказов")
    void notifyAllKeepsOrderAndMixedResults() {
        List<NotificationRequest> requests = List.of(
            request(ChannelType.EMAIL, "user@example.com", "First"),
            request(ChannelType.EMAIL, "bad-address", "Short"),
            request(ChannelType.EMAIL, "bad-address", "x".repeat(40)),
            request(ChannelType.SMS, "+79990000000", "Fourth")
        );

        List<NotificationResult> results = service.notifyAll(requests);

        assertAll(
            () -> assertEquals(4, results.size()),
            () -> assertTrue(results.get(0).success()),
            () -> assertTrue(results.get(0).details().contains("EMAIL")),
            () -> assertTrue(results.get(1).success()),
            () -> assertTrue(results.get(1).details().contains("резерв")),
            () -> assertFalse(results.get(2).success()),
            () -> assertFalse(results.get(2).details().contains("резерв")),
            () -> assertTrue(results.get(3).success()),
            () -> assertTrue(results.get(3).details().contains("SMS"))
        );
    }

    @Test
    @DisplayName("notifyAll(null) отклоняется с REQUEST_INVALID")
    void nullBatchIsRejected() {
        NotificationValidationException error = assertThrows(NotificationValidationException.class,
            () -> service.notifyAll(null));

        assertEquals(NotificationValidationException.Reason.REQUEST_INVALID, error.reason());
    }

    @Test
    @DisplayName("Своя политика резерва передаётся в сервис через конструктор")
    void customPolicyIsInjected() {
        NotificationService strict = new NotificationService(factory, new FallbackPolicy(10));

        NotificationResult ten = strict.notify(request(ChannelType.SMS, "+7999", "x".repeat(10)));
        NotificationResult eleven = strict.notify(request(ChannelType.SMS, "+7999", "x".repeat(11)));

        assertAll(
            () -> assertTrue(ten.success()),
            () -> assertFalse(eleven.success()),
            () -> assertEquals(10, strict.fallbackPolicy().maxMessageLength())
        );
    }

    private static NotificationChannel fakeChannel(boolean success, String details) {
        return new NotificationChannel() {
            @Override
            public boolean supports(NotificationRequest request) {
                return true;
            }

            @Override
            public NotificationResult send(NotificationRequest request) {
                return new NotificationResult(success, details);
            }
        };
    }
}
