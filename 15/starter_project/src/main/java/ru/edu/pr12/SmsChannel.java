package ru.edu.pr12;

/**
 * SMS-канал: российский номер в формате +7 и 10 цифр.
 */
public final class SmsChannel implements NotificationChannel {

    @Override
    public boolean supports(NotificationRequest request) {
        return request != null
            && request.type() == ChannelType.SMS
            && request.recipient() != null
            && SMS_PATTERN.matcher(request.recipient().trim()).matches();
    }

    @Override
    public NotificationResult send(NotificationRequest request) {
        if (request == null) {
            return NotificationResult.fail("SMS: запрос не задан");
        }
        if (!supports(request)) {
            return NotificationResult.fail("SMS: некорректный номер «" + request.recipient() + "»");
        }
        return NotificationResult.ok("SMS отправлено на " + request.trimmedRecipient());
    }
}
