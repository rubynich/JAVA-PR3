package ru.edu.pr13;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Демонстрационный сценарий приложения.
 *
 * Здесь нет предметных правил: только сборка объектов, загрузка данных,
 * вызов сервиса и печать результата. Вся логика лежит в
 * {@link BookingService}, {@link BookingValidator} и {@link BookingPolicy}.
 */
public final class Demo {

    /** Опорное время сценария: набор sample.csv привязан к 10 марта 2026. */
    private static final LocalDateTime CLOCK = LocalDateTime.of(2026, 3, 10, 7, 30);

    private Demo() {
    }

    public static void main(String[] args) throws IOException {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true,
            StandardCharsets.UTF_8));

        Path file = Path.of(args.length > 0 ? args[0] : "data/sample.csv");
        BookingPolicy policy = BookingPolicy.variant6();
        InMemoryBookingRepository repository = new InMemoryBookingRepository();
        BookingService service = new BookingService(repository, policy);

        System.out.println("== Практическая работа 13. Бронирование переговорных ==");
        System.out.println("Вариант " + BookingPolicy.VARIANT + ": буфер между бронированиями "
            + policy.buffer().toMinutes() + " минут");
        System.out.println("Правила: от " + policy.minDuration().toMinutes() + " минут до "
            + policy.maxDuration().toHours() + " часов, начало не раньше " + CLOCK);
        System.out.println();

        CsvBookingReader reader = new CsvBookingReader();
        CsvLoadReport report = reader.load(file);
        System.out.println("Загрузка " + file + ": принято " + report.accepted()
            + ", отклонено " + report.rejected());
        report.errors().forEach(error -> System.out.println("  отказ: " + error));
        System.out.println();

        report.bookings().forEach(repository::save);

        System.out.println("Бронирования в системе:");
        service.bookings().forEach(booking -> System.out.println("  " + booking));
        System.out.println();

        System.out.println("Конфликты в исходных данных (буфер "
            + policy.buffer().toMinutes() + " минут):");
        List<String> conflicts = conflictingPairs(service.bookings(), policy);
        if (conflicts.isEmpty()) {
            System.out.println("  нет");
        } else {
            conflicts.forEach(line -> System.out.println("  " + line));
        }
        System.out.println();

        System.out.println("Свободные окна A101 с 09:00 до 18:00:");
        service.freeSlots("A101", new TimeSlot(
                LocalDateTime.of(2026, 3, 10, 9, 0),
                LocalDateTime.of(2026, 3, 10, 18, 0)))
            .forEach(slot -> System.out.println("  " + slot.describe()));
        System.out.println();

        TimeSlot query = new TimeSlot(LocalDateTime.of(2026, 3, 10, 12, 0),
            LocalDateTime.of(2026, 3, 10, 12, 30));
        int before = repository.size();
        boolean available = service.isAvailable("A101", query);
        System.out.println("Проверка доступности A101 " + query.describe() + ": "
            + (available ? "свободно" : "занято")
            + ", записей до проверки " + before + ", после " + repository.size());
        System.out.println();

        System.out.println("Попытки бронирования:");
        attempt(service, new BookingRequest("A101", "Смирнов",
            new TimeSlot(LocalDateTime.of(2026, 3, 10, 12, 0),
                LocalDateTime.of(2026, 3, 10, 12, 30)), "Планёрка"));
        attempt(service, new BookingRequest("A101", "Смирнов",
            new TimeSlot(LocalDateTime.of(2026, 3, 10, 17, 0),
                LocalDateTime.of(2026, 3, 10, 17, 10)), "Десять минут"));
        attempt(service, new BookingRequest("B202", "Смирнов",
            new TimeSlot(LocalDateTime.of(2026, 3, 10, 6, 0),
                LocalDateTime.of(2026, 3, 10, 7, 0)), "Раньше времени"));
        attempt(service, new BookingRequest("B202", "Смирнов",
            new TimeSlot(LocalDateTime.of(2026, 3, 10, 23, 30),
                LocalDateTime.of(2026, 3, 11, 1, 30)), "Ночной созвон"));

        System.out.println();
        System.out.println("Итог: в системе " + service.bookings().size() + " бронирований");
    }

    private static void attempt(BookingService service, BookingRequest request) {
        try {
            Booking booking = service.book(request, CLOCK);
            System.out.println("  OK   " + booking);
        } catch (BookingValidationException error) {
            System.out.println("  ОТКАЗ (" + error.reason() + ") " + error.getMessage());
        }
    }

    private static List<String> conflictingPairs(List<Booking> bookings, BookingPolicy policy) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < bookings.size(); i++) {
            for (int j = i + 1; j < bookings.size(); j++) {
                Booking left = bookings.get(i);
                Booking right = bookings.get(j);
                if (left.sameRoom(right.room())
                    && left.slot().conflictsWith(right.slot(), policy.buffer())) {
                    result.add(left.id() + " и " + right.id() + ": "
                        + left.slot().describe() + " / " + right.slot().describe());
                }
            }
        }
        return result;
    }
}
