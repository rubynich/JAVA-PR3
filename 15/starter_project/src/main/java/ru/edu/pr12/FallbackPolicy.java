package ru.edu.pr12;

/**
 * Политика резервного канала — индивидуальная часть варианта 6.
 *
 * Правило: если основной канал не смог отправить сообщение и длина сообщения
 * не превышает 35 символов, сервис повторяет отправку через INTERNAL на
 * служебную учётную запись {@value #FALLBACK_RECIPIENT}. Длинные сообщения
 * не дублируются во внутренний журнал, чтобы не раскрывать содержимое и не
 * засорять его; в этом случае возвращается исходный отказ.
 *
 * Значение 35 хранится только здесь, поэтому изменение требования затрагивает
 * ровно один класс.
 */
public final class FallbackPolicy {

    /** Номер варианта индивидуальной части. */
    public static final int VARIANT = 6;

    /** Вариант 6: резерв допускается для сообщений не длиннее 35 символов. */
    public static final int MAX_FALLBACK_MESSAGE_LENGTH = 35;

    /** Резервный канал варианта 6. */
    public static final ChannelType FALLBACK_TYPE = ChannelType.INTERNAL;

    /** Служебный адресат резервного канала. */
    public static final String FALLBACK_RECIPIENT = "u-000";

    private final int maxMessageLength;

    public FallbackPolicy(int maxMessageLength) {
        if (maxMessageLength < 0) {
            throw new NotificationValidationException(
                NotificationValidationException.Reason.CONFIGURATION_INVALID,
                "Максимальная длина резервного сообщения не может быть отрицательной: " + maxMessageLength);
        }
        this.maxMessageLength = maxMessageLength;
    }

    public static FallbackPolicy variant6() {
        return new FallbackPolicy(MAX_FALLBACK_MESSAGE_LENGTH);
    }

    /**
     * Разрешает резерв только после неуспеха основного канала и только для
     * короткого сообщения. Успешную отправку повторять нельзя.
     */
    public boolean allows(NotificationRequest request, NotificationResult primaryResult) {
        return request != null
            && primaryResult != null
            && !primaryResult.success()
            && request.message() != null
            && request.message().length() <= maxMessageLength;
    }

    /** Формирует запрос для резервного канала, сохраняя текст сообщения. */
    public NotificationRequest fallbackRequest(NotificationRequest original) {
        if (original == null) {
            throw new NotificationValidationException(
                NotificationValidationException.Reason.REQUEST_INVALID,
                "Исходный запрос не задан");
        }
        return new NotificationRequest(FALLBACK_TYPE, FALLBACK_RECIPIENT, original.message());
    }

    public int maxMessageLength() {
        return maxMessageLength;
    }

    public ChannelType fallbackType() {
        return FALLBACK_TYPE;
    }

    @Override
    public String toString() {
        return "FallbackPolicy{variant=%d, fallback=%s→%s, maxLength=%d}"
            .formatted(VARIANT, FALLBACK_TYPE, FALLBACK_RECIPIENT, maxMessageLength);
    }
}
