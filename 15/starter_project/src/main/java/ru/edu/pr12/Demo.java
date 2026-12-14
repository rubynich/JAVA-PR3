package ru.edu.pr12;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * Демонстрация: композиция зависимостей, добавление нового канала через
 * регистрацию в фабрике, загрузка CSV и работа политики резервного канала
 * варианта 6.
 */
public final class Demo {

    private Demo() {
    }

    public static void main(String[] args) throws IOException {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        Path file = Path.of(args.length > 0 ? args[0] : "data/sample.csv");

        // Точка сборки: новый канал добавляется одной регистрацией,
        // существующие каналы, фабрика и сервис не изменяются.
        ChannelFactory factory = new ChannelFactory()
            .register(ChannelType.PUSH, PushChannel::new);
        FallbackPolicy policy = FallbackPolicy.variant6();
        NotificationService service = new NotificationService(factory, policy);

        System.out.println("== Практическая работа 15. Модуль уведомлений, вариант " + FallbackPolicy.VARIANT + " ==");
        System.out.println("Каналы: " + factory.registeredTypes());
        System.out.println("Политика: " + policy);
        System.out.println();

        CsvNotificationReader reader = new CsvNotificationReader();
        CsvLoadReport report = reader.load(file);
        System.out.println("Загрузка " + file + ": принято " + report.accepted()
            + ", отклонено " + report.rejected());
        report.errors().forEach(error -> System.out.println("  отказ: " + error));
        System.out.println();

        System.out.println("Отправка уведомлений:");
        List<NotificationRequest> requests = report.requests();
        List<NotificationResult> results = service.notifyAll(requests);
        int ok = 0;
        int failed = 0;
        int fallback = 0;
        for (int i = 0; i < requests.size(); i++) {
            NotificationRequest request = requests.get(i);
            NotificationResult result = results.get(i);
            if (result.success()) {
                ok++;
            } else {
                failed++;
            }
            if (result.success() && result.details().contains("резерв")) {
                fallback++;
            }
            System.out.println("  %-8s %-18s «%s» → %s: %s".formatted(
                request.type(), request.recipient(), request.message(),
                result.success() ? "OK" : "ОТКАЗ", result.details()));
        }
        System.out.println();
        System.out.println("Итого: успешно " + ok + ", отказов " + failed + ", из них через резерв " + fallback);
        System.out.println();
        System.out.println("Вариант 6: резерв INTERNAL (u-000) используется при отказе основного канала,"
            + " только если сообщение не длиннее " + policy.maxMessageLength() + " символов.");
        System.out.println("Длинные сообщения не дублируются в резервный канал; возвращается исходный отказ.");
    }
}
