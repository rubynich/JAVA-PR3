package ru.edu.pr12;

/**
 * Внутренний канал: адресат — учётная запись вида u-100.
 * Этот же канал используется как резервный в варианте 6.
 */
public final class InternalChannel implements NotificationChannel {

    @Override
    public boolean supports(NotificationRequest request) {
        return request != null
            && request.type() == ChannelType.INTERNAL
            && request.recipient() != null
            && INTERNAL_PATTERN.matcher(request.recipient().trim()).matches();
    }

    @Override
    public NotificationResult send(NotificationRequest request) {
        if (request == null) {
            return NotificationResult.fail("INTERNAL: запрос не задан");
        }
        if (!supports(request)) {
            return NotificationResult.fail("INTERNAL: некорректная учётная запись «" + request.recipient() + "»");
        }
        return NotificationResult.ok("INTERNAL отправлено на " + request.trimmedRecipient());
    }
}
