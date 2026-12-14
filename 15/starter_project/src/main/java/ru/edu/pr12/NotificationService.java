package ru.edu.pr12;

import java.util.ArrayList;
import java.util.List;

/**
 * Координатор отправки уведомлений.
 *
 * Зависимости (фабрика каналов и политика резерва) передаются через
 * конструктор. Сервис работает только с интерфейсом {@link NotificationChannel}
 * и не содержит {@code instanceof}, switch по типам и создания конкретных
 * каналов — выбор реализации полностью делегирован фабрике.
 */
public final class NotificationService {

    private final ChannelFactory factory;
    private final FallbackPolicy fallbackPolicy;

    public NotificationService(ChannelFactory factory) {
        this(factory, FallbackPolicy.variant6());
    }

    public NotificationService(ChannelFactory factory, FallbackPolicy fallbackPolicy) {
        if (factory == null) {
            throw new NotificationValidationException(
                NotificationValidationException.Reason.CONFIGURATION_INVALID,
                "Фабрика каналов не задана");
        }
        if (fallbackPolicy == null) {
            throw new NotificationValidationException(
                NotificationValidationException.Reason.CONFIGURATION_INVALID,
                "Политика резервного канала не задана");
        }
        this.factory = factory;
        this.fallbackPolicy = fallbackPolicy;
    }

    public FallbackPolicy fallbackPolicy() {
        return fallbackPolicy;
    }

    /**
     * Общая валидация → выбор канала фабрикой → отправка через интерфейс.
     * При отказе и выполнении политики варианта 6 выполняется один резервный
     * вызов INTERNAL. Исключения конфигурации не выходят наружу: вызывающая
     * сторона получает предсказуемый {@link NotificationResult}.
     */
    public NotificationResult notify(NotificationRequest request) {
        if (request == null) {
            return NotificationResult.fail("запрос не задан");
        }
        String commonError = request.commonError();
        if (commonError != null) {
            return NotificationResult.fail("некорректный запрос: " + commonError);
        }

        NotificationChannel primary;
        try {
            primary = factory.get(request.type());
        } catch (NotificationValidationException error) {
            return NotificationResult.fail(error.getMessage());
        }

        NotificationResult primaryResult = primary.send(request);
        if (primaryResult.success()) {
            return primaryResult;
        }
        if (!fallbackPolicy.allows(request, primaryResult)) {
            return primaryResult;
        }

        return sendFallback(request, primaryResult);
    }

    private NotificationResult sendFallback(NotificationRequest request, NotificationResult primaryResult) {
        try {
            NotificationChannel fallback = factory.get(fallbackPolicy.fallbackType());
            NotificationResult fallbackResult = fallback.send(fallbackPolicy.fallbackRequest(request));
            if (fallbackResult.success()) {
                return NotificationResult.ok(
                    primaryResult.details() + " | резерв: " + fallbackResult.details());
            }
            return NotificationResult.fail(
                primaryResult.details() + " | резерв не удался: " + fallbackResult.details());
        } catch (NotificationValidationException error) {
            return NotificationResult.fail(
                primaryResult.details() + " | резерв недоступен: " + error.getMessage());
        }
    }

    /** Пакетная отправка сохраняет порядок входного списка. */
    public List<NotificationResult> notifyAll(List<NotificationRequest> requests) {
        if (requests == null) {
            throw new NotificationValidationException(
                NotificationValidationException.Reason.REQUEST_INVALID,
                "Список запросов не задан");
        }
        List<NotificationResult> results = new ArrayList<>(requests.size());
        for (NotificationRequest request : requests) {
            results.add(notify(request));
        }
        return results;
    }
}
