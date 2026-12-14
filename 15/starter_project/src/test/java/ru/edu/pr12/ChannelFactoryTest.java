package ru.edu.pr12;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Фабрика только создаёт каналы по типу и не выполняет отправку.
 * Новый канал добавляется регистрацией, а не правкой существующих классов.
 */
class ChannelFactoryTest {

    @Test
    @DisplayName("По умолчанию зарегистрированы EMAIL, SMS, INTERNAL, а PUSH — нет")
    void defaultRegistrations() {
        ChannelFactory factory = new ChannelFactory();

        assertAll(
            () -> assertEquals(Set.of(ChannelType.EMAIL, ChannelType.SMS, ChannelType.INTERNAL),
                factory.registeredTypes()),
            () -> assertTrue(factory.isRegistered(ChannelType.EMAIL)),
            () -> assertTrue(factory.isRegistered(ChannelType.SMS)),
            () -> assertTrue(factory.isRegistered(ChannelType.INTERNAL)),
            () -> assertFalse(factory.isRegistered(ChannelType.PUSH))
        );
    }

    @Test
    @DisplayName("get создаёт канал нужного типа")
    void getCreatesRequestedImplementation() {
        ChannelFactory factory = new ChannelFactory();

        assertAll(
            () -> assertTrue(factory.get(ChannelType.EMAIL) instanceof EmailChannel),
            () -> assertTrue(factory.get(ChannelType.SMS) instanceof SmsChannel),
            () -> assertTrue(factory.get(ChannelType.INTERNAL) instanceof InternalChannel)
        );
    }

    @Test
    @DisplayName("Каждый вызов get возвращает новый экземпляр канала")
    void getReturnsNewInstance() {
        ChannelFactory factory = new ChannelFactory();

        assertNotSame(factory.get(ChannelType.EMAIL), factory.get(ChannelType.EMAIL));
    }

    @Test
    @DisplayName("PUSH регистрируется в точке сборки без изменения фабрики и старых каналов")
    void pushIsRegisteredOnDemand() {
        ChannelFactory factory = new ChannelFactory()
            .register(ChannelType.PUSH, PushChannel::new);

        NotificationChannel push = factory.get(ChannelType.PUSH);
        NotificationRequest request = new NotificationRequest(ChannelType.PUSH, "dev-abc123", "Build finished");

        assertAll(
            () -> assertTrue(push instanceof PushChannel),
            () -> assertTrue(factory.isRegistered(ChannelType.PUSH)),
            () -> assertTrue(push.supports(request)),
            () -> assertTrue(push.send(request).success())
        );
    }

    @Test
    @DisplayName("Незарегистрированный канал и null-тип дают UNKNOWN_CHANNEL")
    void unknownChannelIsRejected() {
        ChannelFactory factory = new ChannelFactory();

        NotificationValidationException push = assertThrows(NotificationValidationException.class,
            () -> factory.get(ChannelType.PUSH));
        NotificationValidationException nullType = assertThrows(NotificationValidationException.class,
            () -> factory.get(null));

        assertAll(
            () -> assertEquals(NotificationValidationException.Reason.UNKNOWN_CHANNEL, push.reason()),
            () -> assertTrue(push.getMessage().contains("не зарегистрирован")),
            () -> assertEquals(NotificationValidationException.Reason.UNKNOWN_CHANNEL, nullType.reason())
        );
    }

    @Test
    @DisplayName("null-поставщик и поставщик, вернувший null, отклоняются с CONFIGURATION_INVALID")
    void brokenSupplierIsRejected() {
        ChannelFactory factory = new ChannelFactory();

        NotificationValidationException nullSupplier = assertThrows(NotificationValidationException.class,
            () -> factory.register(ChannelType.PUSH, null));
        factory.register(ChannelType.INTERNAL, () -> null);
        NotificationValidationException nullChannel = assertThrows(NotificationValidationException.class,
            () -> factory.get(ChannelType.INTERNAL));

        assertAll(
            () -> assertEquals(NotificationValidationException.Reason.CONFIGURATION_INVALID, nullSupplier.reason()),
            () -> assertEquals(NotificationValidationException.Reason.CONFIGURATION_INVALID, nullChannel.reason())
        );
    }

    @Test
    @DisplayName("Регистрация возвращает эту же фабрику для цепочки вызовов")
    void registerReturnsSameFactory() {
        ChannelFactory factory = new ChannelFactory();

        assertSame(factory, factory.register(ChannelType.PUSH, PushChannel::new));
    }

    @Test
    @DisplayName("Повторная регистрация заменяет поставщика: так подменяют канал в тестах")
    void registrationCanBeOverriddenForTests() {
        ChannelFactory factory = new ChannelFactory();
        NotificationChannel fake = new NotificationChannel() {
            @Override
            public boolean supports(NotificationRequest request) {
                return true;
            }

            @Override
            public NotificationResult send(NotificationRequest request) {
                return NotificationResult.ok("fake");
            }
        };
        factory.register(ChannelType.EMAIL, () -> fake);

        assertSame(fake, factory.get(ChannelType.EMAIL));
        assertTrue(factory.get(ChannelType.EMAIL).send(
            new NotificationRequest(ChannelType.EMAIL, "user@example.com", "Hi")).success());
    }
}
