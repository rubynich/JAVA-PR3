package ru.edu.pr12;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Каждый канал сам проверяет своего адресата (стратегия).
 * Проверки покрывают корректные, граничные и некорректные адреса.
 */
class ChannelValidationTest {

    private static NotificationRequest request(ChannelType type, String recipient) {
        return new NotificationRequest(type, recipient, "Test message");
    }

    static Stream<Arguments> validPairs() {
        return Stream.of(
            Arguments.of("EMAIL", new EmailChannel(), ChannelType.EMAIL, "user@example.com"),
            Arguments.of("EMAIL с плюсом и пробелами", new EmailChannel(), ChannelType.EMAIL, "  user.name+tag@sub.example.org  "),
            Arguments.of("EMAIL минимальный", new EmailChannel(), ChannelType.EMAIL, "a@b.co"),
            Arguments.of("SMS", new SmsChannel(), ChannelType.SMS, "+79990000000"),
            Arguments.of("SMS нулевой", new SmsChannel(), ChannelType.SMS, "+70000000000"),
            Arguments.of("INTERNAL", new InternalChannel(), ChannelType.INTERNAL, "u-100"),
            Arguments.of("INTERNAL три цифры", new InternalChannel(), ChannelType.INTERNAL, "u-000"),
            Arguments.of("PUSH", new PushChannel(), ChannelType.PUSH, "dev-abc123"),
            Arguments.of("PUSH ровно 6 символов", new PushChannel(), ChannelType.PUSH, "dev-ABC123")
        );
    }

    static Stream<Arguments> invalidPairs() {
        return Stream.of(
            Arguments.of("EMAIL без @", new EmailChannel(), ChannelType.EMAIL, "bad-address"),
            Arguments.of("EMAIL без TLD", new EmailChannel(), ChannelType.EMAIL, "user@example"),
            Arguments.of("EMAIL с одной буквой TLD", new EmailChannel(), ChannelType.EMAIL, "user@example.c"),
            Arguments.of("EMAIL с пробелом", new EmailChannel(), ChannelType.EMAIL, "user name@example.com"),
            Arguments.of("EMAIL пустой", new EmailChannel(), ChannelType.EMAIL, "   "),
            Arguments.of("SMS без +7", new SmsChannel(), ChannelType.SMS, "9990000000"),
            Arguments.of("SMS 9 цифр", new SmsChannel(), ChannelType.SMS, "+7999000000"),
            Arguments.of("SMS 11 цифр", new SmsChannel(), ChannelType.SMS, "+799900000000"),
            Arguments.of("SMS с буквами", new SmsChannel(), ChannelType.SMS, "+7999abc0000"),
            Arguments.of("INTERNAL две цифры", new InternalChannel(), ChannelType.INTERNAL, "u-10"),
            Arguments.of("INTERNAL буквы", new InternalChannel(), ChannelType.INTERNAL, "u-abc"),
            Arguments.of("INTERNAL email", new InternalChannel(), ChannelType.INTERNAL, "user@example.com"),
            Arguments.of("PUSH 5 символов", new PushChannel(), ChannelType.PUSH, "dev-abc12"),
            Arguments.of("PUSH дефис внутри токена", new PushChannel(), ChannelType.PUSH, "dev-ab-c12"),
            Arguments.of("PUSH пустой", new PushChannel(), ChannelType.PUSH, "   ")
        );
    }

    @ParameterizedTest(name = "{0} принимает адресата {3}")
    @MethodSource("validPairs")
    void validRecipientIsSupported(String name, NotificationChannel channel, ChannelType type, String recipient) {
        NotificationRequest request = request(type, recipient);

        assertAll(
            () -> assertTrue(channel.supports(request)),
            () -> assertTrue(channel.send(request).success())
        );
    }

    @ParameterizedTest(name = "{0} отклоняет адресата {3}")
    @MethodSource("invalidPairs")
    void invalidRecipientIsRejected(String name, NotificationChannel channel, ChannelType type, String recipient) {
        NotificationRequest request = request(type, recipient);

        assertAll(
            () -> assertFalse(channel.supports(request)),
            () -> assertFalse(channel.send(request).success())
        );
    }

    @Test
    @DisplayName("Канал не берёт запрос чужого типа даже с подходящим адресатом")
    void channelRejectsForeignType() {
        assertAll(
            () -> assertFalse(new EmailChannel().supports(request(ChannelType.SMS, "user@example.com"))),
            () -> assertFalse(new SmsChannel().supports(request(ChannelType.EMAIL, "+79990000000"))),
            () -> assertFalse(new InternalChannel().supports(request(ChannelType.EMAIL, "u-100"))),
            () -> assertFalse(new PushChannel().supports(request(ChannelType.INTERNAL, "dev-abc123")))
        );
    }

    @Test
    @DisplayName("null-запрос и null-адресат отклоняются без исключения")
    void nullValuesAreRejectedSafely() {
        NotificationChannel[] channels = {
            new EmailChannel(), new SmsChannel(), new InternalChannel(), new PushChannel()
        };
        for (NotificationChannel channel : channels) {
            assertAll(
                () -> assertFalse(channel.supports(null)),
                () -> assertFalse(channel.send(null).success()),
                () -> assertFalse(channel.supports(new NotificationRequest(channelType(channel), null, "Text"))),
                () -> assertFalse(channel.send(new NotificationRequest(channelType(channel), null, "Text")).success())
            );
        }
    }

    private static ChannelType channelType(NotificationChannel channel) {
        if (channel instanceof EmailChannel) {
            return ChannelType.EMAIL;
        }
        if (channel instanceof SmsChannel) {
            return ChannelType.SMS;
        }
        if (channel instanceof InternalChannel) {
            return ChannelType.INTERNAL;
        }
        return ChannelType.PUSH;
    }

    @Test
    @DisplayName("Успешная отправка возвращает details с названием канала и адресатом")
    void successDetailsContainChannelAndRecipient() {
        assertAll(
            () -> assertTrue(new EmailChannel().send(request(ChannelType.EMAIL, "user@example.com")).details().contains("EMAIL")),
            () -> assertTrue(new EmailChannel().send(request(ChannelType.EMAIL, "user@example.com")).details().contains("user@example.com")),
            () -> assertTrue(new SmsChannel().send(request(ChannelType.SMS, "+79990000000")).details().contains("SMS")),
            () -> assertTrue(new InternalChannel().send(request(ChannelType.INTERNAL, "u-100")).details().contains("INTERNAL")),
            () -> assertTrue(new PushChannel().send(request(ChannelType.PUSH, "dev-abc123")).details().contains("PUSH"))
        );
    }

    @Test
    @DisplayName("Отказ содержит название канала и не выглядит как успех")
    void failureDetailsExplainRejection() {
        NotificationResult email = new EmailChannel().send(request(ChannelType.EMAIL, "bad-address"));
        NotificationResult sms = new SmsChannel().send(request(ChannelType.SMS, "+7999"));
        NotificationResult internal = new InternalChannel().send(request(ChannelType.INTERNAL, "user@example.com"));
        NotificationResult push = new PushChannel().send(request(ChannelType.PUSH, "dev-12"));

        assertAll(
            () -> assertFalse(email.success()),
            () -> assertTrue(email.details().contains("EMAIL")),
            () -> assertTrue(sms.details().contains("SMS")),
            () -> assertTrue(internal.details().contains("INTERNAL")),
            () -> assertTrue(push.details().contains("PUSH"))
        );
    }
}
