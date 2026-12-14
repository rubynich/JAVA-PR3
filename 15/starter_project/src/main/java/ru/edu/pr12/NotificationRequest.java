package ru.edu.pr12;

/**
 * Запрос на уведомление: канал, адресат и текст.
 *
 * Общие для всех каналов проверки собраны в {@link #commonError()}:
 * тип, адресат и сообщение обязательны, длина сообщения ограничена.
 * Проверка формата адресата сюда не входит — её выполняет конкретный
 * канал, потому что формат зависит от канала.
 */
public record NotificationRequest(ChannelType type, String recipient, String message) {

    /** Верхняя граница длины сообщения для любого канала. */
    public static final int MAX_MESSAGE_LENGTH = 500;

    public String commonError() {
        if (type == null) {
            return "тип канала не задан";
        }
        if (recipient == null || recipient.isBlank()) {
            return "адресат не задан";
        }
        if (message == null || message.isBlank()) {
            return "сообщение не задано";
        }
        if (message.length() > MAX_MESSAGE_LENGTH) {
            return "сообщение длиннее " + MAX_MESSAGE_LENGTH + " символов";
        }
        return null;
    }

    public boolean hasValidCommonData() {
        return commonError() == null;
    }

    public String trimmedRecipient() {
        return recipient == null ? "" : recipient.trim();
    }

    public String trimmedMessage() {
        return message == null ? "" : message.trim();
    }
}
