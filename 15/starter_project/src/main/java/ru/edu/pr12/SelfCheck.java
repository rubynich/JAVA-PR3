package ru.edu.pr12;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Консольная самопроверка без Maven и JUnit.
 * Покрывает каналы, фабрику, политику резерва варианта 6, сервис и CSV.
 */
public final class SelfCheck {

    private static int passed;
    private static int failed;

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        System.out.println("Проверка проекта: практическая работа 15, вариант " + FallbackPolicy.VARIANT);
        System.out.println("Политика: " + FallbackPolicy.variant6());
        System.out.println();

        checkChannels();
        checkFactory();
        checkFallbackPolicy();
        checkService();
        checkCsv();

        System.out.println();
        System.out.println("Итог: " + passed + " успешно, " + failed + " ошибок");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void checkChannels() {
        EmailChannel email = new EmailChannel();
        SmsChannel sms = new SmsChannel();
        InternalChannel internal = new InternalChannel();
        PushChannel push = new PushChannel();

        NotificationRequest goodEmail = request(ChannelType.EMAIL, "user@example.com", "Meeting moved");
        NotificationRequest goodSms = request(ChannelType.SMS, "+79990000000", "Code 1234");
        NotificationRequest goodInternal = request(ChannelType.INTERNAL, "u-100", "Task updated");
        NotificationRequest goodPush = request(ChannelType.PUSH, "dev-abc123", "Build finished");

        check("EMAIL принимает корректный адрес", email.supports(goodEmail));
        check("EMAIL отклоняет адрес без @", !email.supports(request(ChannelType.EMAIL, "bad-address", "Text")));
        check("EMAIL отклоняет адрес без домена верхнего уровня", !email.supports(request(ChannelType.EMAIL, "user@example", "Text")));
        check("EMAIL не берёт запрос чужого типа", !email.supports(request(ChannelType.SMS, "user@example.com", "Text")));
        check("EMAIL.send успешен и содержит адрес",
            email.send(goodEmail).success() && email.send(goodEmail).details().contains("user@example.com"));
        check("EMAIL.send с плохим адресом возвращает отказ",
            !email.send(request(ChannelType.EMAIL, "bad-address", "Text")).success());
        check("EMAIL.send(null) не бросает исключение", !email.send(null).success());

        check("SMS принимает +7 и 10 цифр", sms.supports(goodSms));
        check("SMS отклоняет короткий номер +7999", !sms.supports(request(ChannelType.SMS, "+7999", "Code 42")));
        check("SMS отклоняет 10 цифр без +7", !sms.supports(request(ChannelType.SMS, "9990000000", "Code")));
        check("SMS.send успешен", sms.send(goodSms).success());
        check("SMS.send с коротким номером возвращает отказ",
            !sms.send(request(ChannelType.SMS, "+7999", "Code 42")).success());

        check("INTERNAL принимает u-100", internal.supports(goodInternal));
        check("INTERNAL отклоняет u-10 (меньше трёх цифр)", !internal.supports(request(ChannelType.INTERNAL, "u-10", "Text")));
        check("INTERNAL отклоняет email", !internal.supports(request(ChannelType.INTERNAL, "user@example.com", "Text")));
        check("INTERNAL.send успешен", internal.send(goodInternal).success());

        check("PUSH принимает токен dev-abc123", push.supports(goodPush));
        check("PUSH отклоняет короткий токен dev-12", !push.supports(request(ChannelType.PUSH, "dev-12", "Text")));
        check("PUSH.send успешен", push.send(goodPush).success());
        check("Новый канал PUSH реализует тот же интерфейс", push instanceof NotificationChannel);
    }

    private static void checkFactory() {
        ChannelFactory factory = new ChannelFactory();
        check("Фабрика по умолчанию знает EMAIL, SMS, INTERNAL",
            factory.registeredTypes().containsAll(Set.of(ChannelType.EMAIL, ChannelType.SMS, ChannelType.INTERNAL)));
        check("PUSH не зарегистрирован в фабрике по умолчанию", !factory.isRegistered(ChannelType.PUSH));
        check("Фабрика создаёт EmailChannel по типу EMAIL",
            factory.get(ChannelType.EMAIL) instanceof EmailChannel);
        check("Фабрика создаёт новый экземпляр на каждый вызов",
            factory.get(ChannelType.EMAIL) != factory.get(ChannelType.EMAIL));
        check("Незарегистрированный PUSH даёт UNKNOWN_CHANNEL", throwsReason(
            () -> factory.get(ChannelType.PUSH), NotificationValidationException.Reason.UNKNOWN_CHANNEL));
        check("Регистрация PUSH включает канал без изменения фабрики и других каналов",
            factory.register(ChannelType.PUSH, PushChannel::new).get(ChannelType.PUSH) instanceof PushChannel);
        check("Регистрация с null-поставщиком отклоняется", throwsReason(
            () -> factory.register(ChannelType.PUSH, null), NotificationValidationException.Reason.CONFIGURATION_INVALID));
        check("Поставщик, вернувший null, отклоняется", throwsReason(() -> {
            ChannelFactory broken = new ChannelFactory();
            broken.register(ChannelType.EMAIL, () -> null);
            broken.get(ChannelType.EMAIL);
        }, NotificationValidationException.Reason.CONFIGURATION_INVALID));

        ChannelFactory withFake = new ChannelFactory();
        withFake.register(ChannelType.EMAIL, () -> new NotificationChannel() {
            @Override
            public boolean supports(NotificationRequest request) {
                return true;
            }

            @Override
            public NotificationResult send(NotificationRequest request) {
                return NotificationResult.ok("fake");
            }
        });
        NotificationService fakeService = new NotificationService(withFake);
        NotificationResult fakeResult = fakeService.notify(request(ChannelType.EMAIL, "user@example.com", "Test"));
        check("Сервис тестируется через интерфейс: подменённый канал возвращает свой результат",
            fakeResult.success() && fakeResult.details().equals("fake"));
    }

    private static void checkFallbackPolicy() {
        FallbackPolicy policy = FallbackPolicy.variant6();
        NotificationResult failure = NotificationResult.fail("основной канал недоступен");

        check("Вариант 6: лимит длины резервного сообщения равен 35", policy.maxMessageLength() == 35);
        check("Резерв разрешён при длине сообщения ровно 35", policy.allows(
            request(ChannelType.EMAIL, "bad", "x".repeat(35)), failure));
        check("Резерв запрещён при длине сообщения 36", !policy.allows(
            request(ChannelType.EMAIL, "bad", "x".repeat(36)), failure));
        check("Резерв не выполняется после успешной отправки", !policy.allows(
            request(ChannelType.EMAIL, "user@example.com", "ok"), NotificationResult.ok("доставлено")));
        check("Резерв не выполняется для null-запроса", !policy.allows(null, failure));
        NotificationRequest fallback = policy.fallbackRequest(
            request(ChannelType.EMAIL, "bad", "Short notice"));
        check("Резервный запрос идёт в INTERNAL на u-000 с тем же текстом",
            fallback.type() == ChannelType.INTERNAL
                && fallback.recipient().equals("u-000")
                && fallback.message().equals("Short notice"));
        check("Отрицательный лимит политики отклоняется", throwsReason(
            () -> new FallbackPolicy(-1), NotificationValidationException.Reason.CONFIGURATION_INVALID));
    }

    private static void checkService() throws Exception {
        ChannelFactory factory = new ChannelFactory().register(ChannelType.PUSH, PushChannel::new);
        NotificationService service = new NotificationService(factory, FallbackPolicy.variant6());

        NotificationResult email = service.notify(request(ChannelType.EMAIL, "user@example.com", "Meeting moved"));
        check("Типовой EMAIL: успех без резерва",
            email.success() && !email.details().contains("резерв"));

        NotificationResult sms = service.notify(request(ChannelType.SMS, "+79990000000", "Code 1234"));
        check("Типовой SMS: успех", sms.success());

        NotificationResult internal = service.notify(request(ChannelType.INTERNAL, "u-100", "Task updated"));
        check("Типовой INTERNAL: успех", internal.success());

        NotificationResult push = service.notify(request(ChannelType.PUSH, "dev-abc123", "Build finished"));
        check("Новый PUSH: успех через зарегистрированный канал", push.success());

        NotificationResult shortFallback = service.notify(request(ChannelType.EMAIL, "bad-address", "Short notice"));
        check("Вариант 6: плохой email + короткое сообщение (12) → резерв INTERNAL успешен",
            shortFallback.success()
                && shortFallback.details().contains("резерв")
                && shortFallback.details().contains("u-000"));

        String longMessage = "This message is deliberately longer than thirty-five characters";
        NotificationResult noFallback = service.notify(request(ChannelType.EMAIL, "bad-address", longMessage));
        check("Вариант 6: плохой email + длинное сообщение (63) → отказа без резерва",
            !noFallback.success() && !noFallback.details().contains("резерв"));

        NotificationResult boundary35 = service.notify(request(ChannelType.SMS, "+7999", "x".repeat(35)));
        check("Вариант 6: длина ровно 35 → резерв срабатывает", boundary35.success());
        NotificationResult boundary36 = service.notify(request(ChannelType.SMS, "+7999", "x".repeat(36)));
        check("Вариант 6: длина 36 → резерв не срабатывает", !boundary36.success());

        NotificationResult unknown = new NotificationService(new ChannelFactory())
            .notify(request(ChannelType.PUSH, "dev-abc123", "Build finished"));
        check("Незарегистрированный канал → предсказуемый отказ, а не исключение",
            !unknown.success() && unknown.details().contains("не зарегистрирован"));

        NotificationResult nullRequest = service.notify(null);
        check("null-запрос → отказ «запрос не задан»", !nullRequest.success());

        NotificationResult blankMessage = service.notify(request(ChannelType.EMAIL, "user@example.com", "   "));
        check("Пустое сообщение отклоняется до выбора канала",
            !blankMessage.success() && blankMessage.details().contains("сообщение"));

        NotificationResult tooLong = service.notify(request(ChannelType.EMAIL, "user@example.com", "x".repeat(501)));
        check("Сообщение длиннее 500 символов отклоняется",
            !tooLong.success() && tooLong.details().contains("длиннее"));

        NotificationResult noType = service.notify(request(null, "user@example.com", "Text"));
        check("Запрос без типа канала отклоняется",
            !noType.success() && noType.details().contains("тип канала"));

        check("NotificationService(null) отклоняется", throwsReason(
            () -> new NotificationService(null), NotificationValidationException.Reason.CONFIGURATION_INVALID));
        check("NotificationService(factory, null) отклоняется", throwsReason(
            () -> new NotificationService(factory, null), NotificationValidationException.Reason.CONFIGURATION_INVALID));

        List<NotificationResult> batch = service.notifyAll(List.of(
            request(ChannelType.EMAIL, "user@example.com", "First"),
            request(ChannelType.SMS, "+79990000000", "Second")));
        check("Пакетная отправка сохраняет порядок и размер",
            batch.size() == 2 && batch.get(0).details().contains("EMAIL")
                && batch.get(1).details().contains("SMS"));

        CsvNotificationReader reader = new CsvNotificationReader();
        Path sample = Path.of("data", "sample.csv");
        CsvLoadReport report = reader.load(sample);
        List<NotificationResult> results = service.notifyAll(report.requests());
        long success = results.stream().filter(NotificationResult::success).count();
        long fallbacks = results.stream()
            .filter(r -> r.success() && r.details().contains("резерв")).count();
        check("CSV sample: из 6 запросов 4 успешны напрямую, 1 через резерв, 1 отклонён",
            results.size() == 6 && success == 5 && fallbacks == 1);
    }

    private static void checkCsv() throws Exception {
        CsvNotificationReader reader = new CsvNotificationReader();
        Path sample = Path.of("data", "sample.csv");
        CsvLoadReport report = reader.load(sample);

        check("CSV: принято 6 корректных строк (получено " + report.accepted() + ")", report.accepted() == 6);
        check("CSV: 5 ошибочных строк попали в отчёт (получено " + report.rejected() + ")", report.rejected() == 5);
        check("CSV: первая принятая строка разобрана верно",
            report.requests().get(0).equals(
                new NotificationRequest(ChannelType.EMAIL, "user@example.com", "Meeting moved")));
        check("CSV: строка с плохим email принята читателем (это проверка канала)",
            report.requests().stream().anyMatch(r -> r.recipient().equals("bad-address")));
        check("CSV: пустой тип распознан в строке 8",
            report.errors().stream().anyMatch(e -> e.startsWith("Строка 8:") && e.contains("type")));
        check("CSV: пустой адресат распознан в строке 9",
            report.errors().stream().anyMatch(e -> e.startsWith("Строка 9:") && e.contains("recipient")));
        check("CSV: пустое сообщение распознано в строке 10",
            report.errors().stream().anyMatch(e -> e.startsWith("Строка 10:") && e.contains("message")));
        check("CSV: неизвестный тип XMPP распознан в строке 11",
            report.errors().stream().anyMatch(e -> e.startsWith("Строка 11:") && e.contains("XMPP")));
        check("CSV: лишние колонки распознаны в строке 12",
            report.errors().stream().anyMatch(e -> e.startsWith("Строка 12:") && e.contains("колонки")));

        check("CSV: строгий режим падает на первой ошибке со строкой 8", strictFails(reader, sample, 8));
        check("CSV: отсутствующий файл — контролируемая ошибка", missingFails(reader));

        Path temp = Files.createTempFile("pr15-", ".csv");
        try {
            Files.writeString(temp, "# comment\n\nemail; user@example.com ; Hi\n", StandardCharsets.UTF_8);
            List<NotificationRequest> parsed = reader.read(temp);
            check("CSV: комментарии, пустые строки, регистр и пробелы обрабатываются",
                parsed.size() == 1 && parsed.get(0).type() == ChannelType.EMAIL
                    && parsed.get(0).recipient().equals("user@example.com"));
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static NotificationRequest request(ChannelType type, String recipient, String message) {
        return new NotificationRequest(type, recipient, message);
    }

    private static boolean strictFails(CsvNotificationReader reader, Path file, int expectedLine) {
        try {
            reader.read(file);
            return false;
        } catch (CsvParseException error) {
            return error.lineNumber() == expectedLine;
        } catch (Exception error) {
            return false;
        }
    }

    private static boolean missingFails(CsvNotificationReader reader) {
        try {
            reader.load(Path.of("data", "no-such-file.csv"));
            return false;
        } catch (CsvParseException error) {
            return true;
        } catch (Exception error) {
            return false;
        }
    }

    private static boolean throwsReason(Runnable action, NotificationValidationException.Reason expected) {
        try {
            action.run();
            return false;
        } catch (NotificationValidationException error) {
            return error.reason() == expected;
        }
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS " + name);
        } else {
            failed++;
            System.out.println("FAIL " + name);
        }
    }
}
