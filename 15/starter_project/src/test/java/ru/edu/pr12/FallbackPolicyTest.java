package ru.edu.pr12;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Политика резервного канала — вариант 6 (порог 35 символов).
 */
class FallbackPolicyTest {

    private final FallbackPolicy policy = FallbackPolicy.variant6();
    private final NotificationResult failure = NotificationResult.fail("основной канал недоступен");
    private final NotificationResult success = NotificationResult.ok("доставлено");

    private static NotificationRequest request(String message) {
        return new NotificationRequest(ChannelType.EMAIL, "bad-address", message);
    }

    @Test
    @DisplayName("Вариант 6: лимит 35 символов, резервный канал INTERNAL, адресат u-000")
    void variant6Constants() {
        assertAll(
            () -> assertEquals(6, FallbackPolicy.VARIANT),
            () -> assertEquals(35, policy.maxMessageLength()),
            () -> assertEquals(35, FallbackPolicy.MAX_FALLBACK_MESSAGE_LENGTH),
            () -> assertEquals(ChannelType.INTERNAL, policy.fallbackType()),
            () -> assertEquals("u-000", FallbackPolicy.FALLBACK_RECIPIENT)
        );
    }

    @Test
    @DisplayName("Граница: длина 35 разрешает резерв, длина 36 — уже нет")
    void lengthBoundaryIsInclusive() {
        assertAll(
            () -> assertTrue(policy.allows(request("x".repeat(35)), failure)),
            () -> assertFalse(policy.allows(request("x".repeat(36)), failure)),
            () -> assertTrue(policy.allows(request("x".repeat(1)), failure))
        );
    }

    @Test
    @DisplayName("Резерв не выполняется после успешной отправки основного канала")
    void successDoesNotTriggerFallback() {
        assertAll(
            () -> assertFalse(policy.allows(request("Short notice"), success)),
            () -> assertFalse(policy.allows(request("x".repeat(35)), success))
        );
    }

    @Test
    @DisplayName("null-запрос или null-результат не разрешают резерв")
    void nullValuesDoNotAllowFallback() {
        assertAll(
            () -> assertFalse(policy.allows(null, failure)),
            () -> assertFalse(policy.allows(request("Short notice"), null)),
            () -> assertFalse(policy.allows(null, null))
        );
    }

    @Test
    @DisplayName("fallbackRequest перенаправляет сообщение в INTERNAL на u-000, сохраняя текст")
    void fallbackRequestRedirectsMessage() {
        NotificationRequest original = new NotificationRequest(ChannelType.EMAIL, "bad-address", "Short notice");

        NotificationRequest fallback = policy.fallbackRequest(original);

        assertAll(
            () -> assertEquals(ChannelType.INTERNAL, fallback.type()),
            () -> assertEquals("u-000", fallback.recipient()),
            () -> assertEquals("Short notice", fallback.message()),
            () -> assertTrue(fallback.hasValidCommonData())
        );
    }

    @Test
    @DisplayName("fallbackRequest(null) отклоняется с REQUEST_INVALID")
    void fallbackRequestRejectsNull() {
        NotificationValidationException error = assertThrows(NotificationValidationException.class,
            () -> policy.fallbackRequest(null));

        assertEquals(NotificationValidationException.Reason.REQUEST_INVALID, error.reason());
    }

    @Test
    @DisplayName("Лимит политики параметризуется: при 10 символах 10 разрешено, 11 — нет")
    void limitIsConfigurable() {
        FallbackPolicy tight = new FallbackPolicy(10);

        assertAll(
            () -> assertEquals(10, tight.maxMessageLength()),
            () -> assertTrue(tight.allows(request("x".repeat(10)), failure)),
            () -> assertFalse(tight.allows(request("x".repeat(11)), failure)),
            () -> assertTrue(new FallbackPolicy(0).allows(request(""), failure))
        );
    }

    @Test
    @DisplayName("Отрицательный лимит политики отклоняется с CONFIGURATION_INVALID")
    void negativeLimitIsRejected() {
        NotificationValidationException error = assertThrows(NotificationValidationException.class,
            () -> new FallbackPolicy(-1));

        assertEquals(NotificationValidationException.Reason.CONFIGURATION_INVALID, error.reason());
    }
}
