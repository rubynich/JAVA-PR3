package ru.edu.pr12;

/**
 * Новый push-канал, добавленный без изменения Email/SMS/Internal и сервиса.
 *
 * Достаточно реализовать интерфейс и зарегистрировать фабрику в точке сборки
 * приложения. Ни один существующий класс канала не редактируется.
 */
public final class PushChannel implements NotificationChannel {

    @Override
    public boolean supports(NotificationRequest request) {
        return request != null
            && request.type() == ChannelType.PUSH
            && request.recipient() != null
            && PUSH_PATTERN.matcher(request.recipient().trim()).matches();
    }

    @Override
    public NotificationResult send(NotificationRequest request) {
        if (request == null) {
            return NotificationResult.fail("PUSH: запрос не задан");
        }
        if (!supports(request)) {
            return NotificationResult.fail("PUSH: некорректный токен устройства «" + request.recipient() + "»");
        }
        return NotificationResult.ok("PUSH отправлен на " + request.trimmedRecipient());
    }
}
