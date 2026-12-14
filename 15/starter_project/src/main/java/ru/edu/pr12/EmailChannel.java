package ru.edu.pr12;

/**
 * Email-канал. Проверка адресата инкапсулирована здесь: сервис не знает,
 * что такое корректный email и почему строка отклонена.
 */
public final class EmailChannel implements NotificationChannel {

    @Override
    public boolean supports(NotificationRequest request) {
        return request != null
            && request.type() == ChannelType.EMAIL
            && request.recipient() != null
            && EMAIL_PATTERN.matcher(request.recipient().trim()).matches();
    }

    @Override
    public NotificationResult send(NotificationRequest request) {
        if (request == null) {
            return NotificationResult.fail("EMAIL: запрос не задан");
        }
        if (!supports(request)) {
            return NotificationResult.fail("EMAIL: некорректный адрес «" + request.recipient() + "»");
        }
        return NotificationResult.ok("EMAIL отправлен на " + request.trimmedRecipient());
    }
}
