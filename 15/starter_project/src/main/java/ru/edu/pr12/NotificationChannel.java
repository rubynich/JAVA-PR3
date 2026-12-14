package ru.edu.pr12;

import java.util.regex.Pattern;

/**
 * Общий интерфейс канала (паттерн Strategy).
 *
 * {@code NotificationService} работает только с этим интерфейсом и не знает,
 * какая реализация выбрана. {@link #supports(NotificationRequest)} проверяет
 * адресата по правилам конкретного канала, {@link #send(NotificationRequest)}
 * выполняет отправку и никогда не возвращает {@code null}.
 */
public interface NotificationChannel {

    Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    Pattern SMS_PATTERN = Pattern.compile("^\\+7\\d{10}$");
    Pattern INTERNAL_PATTERN = Pattern.compile("^u-\\d{3,}$");
    Pattern PUSH_PATTERN = Pattern.compile("^dev-[A-Za-z0-9]{6,}$");

    boolean supports(NotificationRequest request);

    NotificationResult send(NotificationRequest request);
}
