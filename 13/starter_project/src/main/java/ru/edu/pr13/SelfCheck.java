package ru.edu.pr13;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Самопроверка проекта без внешних библиотек.
 *
 * Проверяются правила работы, граничные значения, переход через полночь,
 * индивидуальный буфер варианта 6 и предсказуемая обработка ошибок CSV.
 * Запуск: {@code run_selfcheck.bat} из каталога проекта.
 */
public class SelfCheck {

    /** Опорное время для правила «нельзя бронировать в прошлое». */
    private static final LocalDateTime CLOCK = LocalDateTime.of(2026, 3, 10, 7, 30);
    private static final LocalDateTime DAY = LocalDateTime.of(2026, 3, 10, 0, 0);

    private static int passed;
    private static int failed;

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true,
            StandardCharsets.UTF_8));

        BookingPolicy policy = BookingPolicy.variant6();
        BookingValidator validator = new BookingValidator(policy);

        System.out.println("Проверка проекта: практическая работа 13, вариант " + BookingPolicy.VARIANT);
        System.out.println("Политика: " + policy);
        System.out.println();

        checkIntervalInvariants();
        checkDurationBounds(validator);
        checkPastRule(validator);
        checkOverlaps();
        checkBufferVariant6(policy);
        checkMidnight();
        checkAvailabilityIsReadOnly(policy);
        checkServiceScenario(policy);
        checkRepository();
        checkCsv();
        checkFreeSlots(policy);

        System.out.println();
        System.out.println("Итог: " + passed + " успешно, " + failed + " ошибок");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void checkIntervalInvariants() {
        check("Окончание равно началу — интервал отклоняется",
            failsWith(() -> new TimeSlot(at(9, 0), at(9, 0)), IllegalArgumentException.class));
        check("Окончание раньше начала — интервал отклоняется",
            failsWith(() -> new TimeSlot(at(10, 0), at(9, 0)), IllegalArgumentException.class));
        check("Пустое начало — интервал отклоняется",
            failsWith(() -> new TimeSlot(null, at(10, 0)), IllegalArgumentException.class));
        check("TimeSlot.of(начало, 45 мин) даёт окончание 09:45",
            TimeSlot.of(at(9, 0), Duration.ofMinutes(45)).end().equals(at(9, 45)));
        check("Длительность интервала 09:00-10:30 равна 90 минут",
            new TimeSlot(at(9, 0), at(10, 30)).duration().equals(Duration.ofMinutes(90)));
    }

    private static void checkDurationBounds(BookingValidator validator) {
        check("Нижняя граница: 15 минут допустима",
            reasonOf(() -> validator.validate(new TimeSlot(at(9, 0), at(9, 15)), CLOCK)) == null);
        check("Ниже границы: 14 минут отклоняется с кодом DURATION_TOO_SHORT",
            reasonOf(() -> validator.validate(new TimeSlot(at(9, 0), at(9, 14)), CLOCK))
                == BookingValidationException.Reason.DURATION_TOO_SHORT);
        check("Верхняя граница: 8 часов допустимы",
            reasonOf(() -> validator.validate(new TimeSlot(at(9, 0), at(17, 0)), CLOCK)) == null);
        check("Выше границы: 8 часов 1 минута отклоняется с кодом DURATION_TOO_LONG",
            reasonOf(() -> validator.validate(new TimeSlot(at(9, 0), at(17, 1)), CLOCK))
                == BookingValidationException.Reason.DURATION_TOO_LONG);
        check("Валидатор без интервала даёт контролируемую ошибку EMPTY_VALUE",
            reasonOf(() -> validator.validate(null, CLOCK))
                == BookingValidationException.Reason.EMPTY_VALUE);
        check("Валидатор без clockNow даёт контролируемую ошибку EMPTY_VALUE",
            reasonOf(() -> validator.validate(new TimeSlot(at(9, 0), at(10, 0)), null))
                == BookingValidationException.Reason.EMPTY_VALUE);
    }

    private static void checkPastRule(BookingValidator validator) {
        check("Начало раньше clockNow отклоняется с кодом START_IN_THE_PAST",
            reasonOf(() -> validator.validate(new TimeSlot(at(7, 0), at(7, 45)), CLOCK))
                == BookingValidationException.Reason.START_IN_THE_PAST);
        check("Начало ровно в clockNow разрешено (граница включена)",
            reasonOf(() -> validator.validate(new TimeSlot(at(7, 30), at(8, 0)), CLOCK)) == null);
    }

    private static void checkOverlaps() {
        TimeSlot first = new TimeSlot(at(9, 0), at(10, 0));
        check("Пересечение: 09:00-10:00 и 09:30-10:30",
            first.overlaps(new TimeSlot(at(9, 30), at(10, 30))));
        check("Соприкосновение границ не является пересечением: 10:00 = 10:00",
            !first.overlaps(new TimeSlot(at(10, 0), at(11, 0))));
        check("Обратный порядок аргументов даёт тот же ответ",
            !new TimeSlot(at(10, 0), at(11, 0)).overlaps(first));
        check("Полное вложение распознаётся как пересечение",
            first.overlaps(new TimeSlot(at(9, 15), at(9, 45))));
        check("Одинаковые часы в разные дни не пересекаются",
            !first.overlaps(new TimeSlot(DAY.plusDays(1).withHour(9), DAY.plusDays(1).withHour(10))));
        check("Интервал до и после не пересекается",
            !first.overlaps(new TimeSlot(at(11, 0), at(12, 0))));
    }

    private static void checkBufferVariant6(BookingPolicy policy) {
        TimeSlot base = new TimeSlot(at(10, 0), at(11, 0));
        TimeSlot gap34 = new TimeSlot(at(11, 34), at(12, 4));
        TimeSlot gap35 = new TimeSlot(at(11, 35), at(12, 5));

        check("Буфер варианта 6 равен 35 минутам",
            policy.buffer().equals(Duration.ofMinutes(35)));
        check("Разрыв 34 минуты — конфликт (меньше буфера)",
            base.conflictsWith(gap34, policy.buffer()));
        check("Разрыв ровно 35 минут — не конфликт (буфер включён)",
            !base.conflictsWith(gap35, policy.buffer()));
        check("Без буфера соседние бронирования 10:00 и 11:00 не конфликтуют",
            !base.conflictsWith(new TimeSlot(at(11, 0), at(11, 50)), Duration.ZERO));
        check("Буфер симметричен: конфликт виден с обеих сторон",
            gap34.conflictsWith(base, policy.buffer())
                == base.conflictsWith(gap34, policy.buffer()));
        check("Отрицательный буфер — ошибка настройки",
            failsWith(() -> base.conflictsWith(gap34, Duration.ofMinutes(-1)),
                IllegalArgumentException.class));
    }

    private static void checkMidnight() {
        TimeSlot night = new TimeSlot(
            LocalDateTime.of(2026, 3, 10, 23, 0),
            LocalDateTime.of(2026, 3, 11, 2, 0));
        check("Переход через полночь: 23:00-02:00 длится 180 минут, а не -21 час",
            night.duration().equals(Duration.ofMinutes(180)));
        check("Переход через полночь распознаётся флагом crossesMidnight",
            night.crossesMidnight());
        check("Бронирование внутри ночного интервала конфликтует с ним",
            night.overlaps(new TimeSlot(
                LocalDateTime.of(2026, 3, 11, 1, 0),
                LocalDateTime.of(2026, 3, 11, 2, 0))));
        check("Ночной интервал корректен по правилам длительности",
            reasonOf(() -> new BookingValidator(BookingPolicy.variant6()).validate(night, CLOCK)) == null);
        check("Сравнение только часов без даты ошибочно: 02:00 < 23:00, хотя конец позже",
            LocalDateTime.of(2026, 3, 11, 2, 0).isAfter(LocalDateTime.of(2026, 3, 10, 23, 0))
                && night.end().toLocalTime().isBefore(night.start().toLocalTime()));
    }

    private static void checkAvailabilityIsReadOnly(BookingPolicy policy) {
        InMemoryBookingRepository repository = new InMemoryBookingRepository();
        Booking existing = new Booking("B-1", "A101", "Иванов",
            new TimeSlot(at(9, 0), at(10, 0)), "Планёрка");
        repository.save(existing);
        BookingService service = new BookingService(repository, policy);

        int before = repository.size();
        boolean busy = service.isAvailable("A101", new TimeSlot(at(9, 30), at(10, 30)));
        boolean freeOtherRoom = service.isAvailable("B202", new TimeSlot(at(9, 30), at(10, 30)));
        boolean freeAfterBuffer = service.isAvailable("A101", new TimeSlot(at(10, 35), at(11, 5)));

        check("isAvailable возвращает false для пересекающегося интервала", !busy);
        check("isAvailable возвращает true для другой комнаты", freeOtherRoom);
        check("isAvailable учитывает буфер: 10:35 свободно, 10:00 нет",
            freeAfterBuffer && !service.isAvailable("A101", new TimeSlot(at(10, 0), at(10, 30))));
        check("isAvailable не изменяет репозиторий", repository.size() == before);
        check("isAvailable не меняет сами данные бронирования",
            repository.findById("B-1").orElseThrow().equals(existing));
        check("conflicts возвращает конкретное мешающее бронирование",
            service.conflicts("A101", new TimeSlot(at(9, 30), at(10, 30)))
                .stream().map(Booking::id).toList().equals(List.of("B-1")));
    }

    private static void checkServiceScenario(BookingPolicy policy) {
        InMemoryBookingRepository repository = new InMemoryBookingRepository();
        BookingService service = new BookingService(repository, policy);

        Booking first = service.book(
            new BookingRequest("A101", "Иванов", new TimeSlot(at(9, 0), at(10, 0)), "Планёрка"),
            CLOCK);
        check("Успешное бронирование получает идентификатор B-1", first.id().equals("B-1"));
        check("После бронирования репозиторий содержит одну запись", repository.size() == 1);

        Booking second = service.book(
            new BookingRequest("A101", "Петров", new TimeSlot(at(10, 35), at(11, 5)), "Созвон"),
            CLOCK);
        check("Второе бронирование получает идентификатор B-2", second.id().equals("B-2"));
        check("Второе бронирование не конфликтует с первым (разрыв 35 минут)",
            repository.size() == 2);

        check("Заявка на занятое время отклоняется с кодом ROOM_BUSY",
            reasonOf(() -> service.book(
                new BookingRequest("A101", "Сидоров", new TimeSlot(at(10, 40), at(11, 20)), "Отчёт"),
                CLOCK)) == BookingValidationException.Reason.ROOM_BUSY);
        check("Заявка короче 15 минут отклоняется до сохранения",
            reasonOf(() -> service.book(
                new BookingRequest("A101", "Сидоров", new TimeSlot(at(12, 0), at(12, 10)), "Правка"),
                CLOCK)) == BookingValidationException.Reason.DURATION_TOO_SHORT
                && repository.size() == 2);
        check("Заявка в прошлом отклоняется",
            reasonOf(() -> service.book(
                new BookingRequest("A101", "Сидоров", new TimeSlot(at(6, 0), at(7, 0)), "Ранее"),
                CLOCK)) == BookingValidationException.Reason.START_IN_THE_PAST);
        check("Пустая комната в заявке — контролируемая ошибка EMPTY_VALUE",
            reasonOf(() -> new BookingRequest("  ", "Сидоров", new TimeSlot(at(12, 0), at(12, 30)), null))
                == BookingValidationException.Reason.EMPTY_VALUE);
        check("Нулевая заявка — контролируемая ошибка EMPTY_VALUE",
            reasonOf(() -> service.book(null, CLOCK))
                == BookingValidationException.Reason.EMPTY_VALUE);

        service.cancel("B-2");
        check("Отмена удаляет бронирование", repository.size() == 1);
        check("Отмена несуществующего бронирования — код NOT_FOUND",
            reasonOf(() -> service.cancel("B-99"))
                == BookingValidationException.Reason.NOT_FOUND);
    }

    private static void checkRepository() {
        InMemoryBookingRepository repository = new InMemoryBookingRepository();
        Booking booking = new Booking("B-1", "A101", "Иванов",
            new TimeSlot(at(9, 0), at(10, 0)), "Планёрка");
        repository.save(booking);

        check("Повторный идентификатор отклоняется с кодом DUPLICATE_ID",
            reasonOf(() -> repository.save(new Booking("B-1", "B202", "Петров",
                new TimeSlot(at(11, 0), at(12, 0)), "Дубль")))
                == BookingValidationException.Reason.DUPLICATE_ID);
        check("Поиск по комнате не учитывает регистр",
            repository.findByRoom("a101").size() == 1);
        check("findAll возвращает копию: изменение списка не ломает хранилище",
            copyIsDetached(repository));
        check("Пустая комната при поиске — контролируемая ошибка EMPTY_VALUE",
            reasonOf(() -> repository.findByRoom(" ")) == BookingValidationException.Reason.EMPTY_VALUE);
    }

    private static boolean copyIsDetached(InMemoryBookingRepository repository) {
        List<Booking> copy = repository.findAll();
        try {
            copy.add(new Booking("B-7", "C303", "Тест",
                new TimeSlot(at(9, 0), at(10, 0)), "Копия"));
        } catch (UnsupportedOperationException expected) {
            return true;
        }
        return repository.size() == 1;
    }

    private static void checkCsv() throws Exception {
        Path file = Path.of("data", "sample.csv");
        CsvBookingReader reader = new CsvBookingReader();
        CsvLoadReport report = reader.load(file);

        check("CSV: корректные строки загружены (" + report.accepted() + ")", report.accepted() == 9);
        check("CSV: три ошибочные строки попали в отчёт", report.rejected() == 3);
        check("CSV: пустое значение даёт сообщение о колонке employee",
            report.errors().stream().anyMatch(error -> error.contains("employee")));
        check("CSV: неверный формат даты-времени распознан",
            report.errors().stream().anyMatch(error -> error.contains("2026-03-10T09:00")));
        check("CSV: повтор идентификатора распознан",
            report.errors().stream().anyMatch(error -> error.contains("повтор идентификатора")));
        check("CSV: строгий режим прерывается на первой ошибке с номером строки",
            strictFailsWithLineNumber(reader, file));
        check("CSV: отсутствующий файл — контролируемая ошибка",
            failsWith(() -> reader.load(Path.of("data", "no-such-file.csv")), CsvParseException.class));
    }

    private static boolean strictFailsWithLineNumber(CsvBookingReader reader, Path file) {
        try {
            reader.read(file);
            return false;
        } catch (CsvParseException error) {
            return error.lineNumber() > 1 && error.getMessage().contains("employee");
        } catch (Exception error) {
            return false;
        }
    }

    private static void checkFreeSlots(BookingPolicy policy) {
        InMemoryBookingRepository repository = new InMemoryBookingRepository();
        repository.save(new Booking("B-1", "A101", "Иванов",
            new TimeSlot(at(9, 0), at(10, 0)), "Планёрка"));
        BookingService service = new BookingService(repository, policy);

        List<TimeSlot> free = service.freeSlots("A101",
            new TimeSlot(at(9, 0), at(12, 0)));
        check("Свободное окно начинается после буфера: 10:35",
            free.size() == 1 && free.get(0).start().equals(at(10, 35)));
        check("Свободное окно заканчивается в конце рабочего дня",
            free.get(0).end().equals(at(12, 0)));
    }

    private static LocalDateTime at(int hour, int minute) {
        return DAY.withHour(hour).withMinute(minute);
    }

    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private static BookingValidationException.Reason reasonOf(Action action) {
        try {
            action.run();
            return null;
        } catch (BookingValidationException error) {
            return error.reason();
        } catch (RuntimeException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    private static boolean failsWith(Action action, Class<? extends RuntimeException> type) {
        try {
            action.run();
            return false;
        } catch (RuntimeException error) {
            return type.isInstance(error);
        } catch (Exception error) {
            return false;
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
