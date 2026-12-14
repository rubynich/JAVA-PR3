package ru.edu.pr12;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Фабрика каналов (упрощённый Factory Method / реестр поставщиков).
 *
 * Фабрика только создаёт канал по типу и не занимается отправкой.
 * Новый канал добавляется через {@link #register(ChannelType, Supplier)} в
 * точке сборки приложения, поэтому существующие классы каналов и сервис
 * остаются без изменений.
 */
public final class ChannelFactory {

    private final Map<ChannelType, Supplier<? extends NotificationChannel>> suppliers =
        new EnumMap<>(ChannelType.class);

    public ChannelFactory() {
        register(ChannelType.EMAIL, EmailChannel::new);
        register(ChannelType.SMS, SmsChannel::new);
        register(ChannelType.INTERNAL, InternalChannel::new);
    }

    /** Регистрирует или заменяет поставщика канала; возвращает this для цепочки. */
    public ChannelFactory register(ChannelType type, Supplier<? extends NotificationChannel> supplier) {
        if (type == null) {
            throw configurationError("Тип канала не задан");
        }
        if (supplier == null) {
            throw configurationError("Поставщик канала не задан для " + type);
        }
        suppliers.put(type, supplier);
        return this;
    }

    /** Создаёт новый экземпляр канала; каждый вызов возвращает новый объект. */
    public NotificationChannel get(ChannelType type) {
        if (type == null) {
            throw unknownChannel("Тип канала не задан");
        }
        Supplier<? extends NotificationChannel> supplier = suppliers.get(type);
        if (supplier == null) {
            throw unknownChannel("Канал " + type + " не зарегистрирован");
        }
        NotificationChannel channel = supplier.get();
        if (channel == null) {
            throw configurationError("Поставщик канала " + type + " вернул null");
        }
        return channel;
    }

    public boolean isRegistered(ChannelType type) {
        return type != null && suppliers.containsKey(type);
    }

    public Set<ChannelType> registeredTypes() {
        return Set.copyOf(suppliers.keySet());
    }

    private static NotificationValidationException unknownChannel(String message) {
        return new NotificationValidationException(
            NotificationValidationException.Reason.UNKNOWN_CHANNEL, message);
    }

    private static NotificationValidationException configurationError(String message) {
        return new NotificationValidationException(
            NotificationValidationException.Reason.CONFIGURATION_INVALID, message);
    }
}
