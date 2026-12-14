package ru.edu.pr13;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Координатор сценария бронирования.
 *
 * Сервис знает порядок шагов: проверить интервал, проверить занятость,
 * сохранить. Сами проверки вынесены в {@link BookingValidator} и в
 * {@link TimeSlot}, а хранение — в {@link BookingRepository}.
 */
public class BookingService {

    private final BookingRepository repository;
    private final BookingPolicy policy;
    private final BookingValidator validator;
    private int sequence;

    public BookingService(BookingRepository repository, BookingPolicy policy) {
        if (repository == null) {
            throw new IllegalArgumentException("Репозиторий бронирований не задан");
        }
        if (policy == null) {
            throw new IllegalArgumentException("Политика бронирования не задана");
        }
        this.repository = repository;
        this.policy = policy;
        this.validator = new BookingValidator(policy);
    }

    public BookingPolicy policy() {
        return policy;
    }

    public List<Booking> bookings() {
        return repository.findAll();
    }

    /**
     * Список бронирований комнаты, которые конфликтуют с интервалом
     * с учётом буфера варианта. Метод только читает репозиторий.
     */
    public List<Booking> conflicts(String room, TimeSlot slot) {
        if (room == null || room.isBlank()) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Не указана переговорная комната");
        }
        if (slot == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Интервал бронирования не задан");
        }
        return repository.findByRoom(room).stream()
            .filter(booking -> booking.slot().conflictsWith(slot, policy.buffer()))
            .toList();
    }

    /** Проверка доступности: интервал свободен, если конфликтов нет. */
    public boolean isAvailable(String room, TimeSlot slot) {
        return conflicts(room, slot).isEmpty();
    }

    /**
     * Основной сценарий: валидация интервала, проверка занятости,
     * создание и сохранение бронирования.
     */
    public Booking book(BookingRequest request, LocalDateTime clockNow) {
        if (request == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Заявка на бронирование не задана");
        }
        validator.validate(request.slot(), clockNow);

        List<Booking> conflicts = conflicts(request.room(), request.slot());
        if (!conflicts.isEmpty()) {
            String details = conflicts.stream()
                .map(booking -> booking.id() + " " + booking.slot().describe())
                .reduce((left, right) -> left + "; " + right)
                .orElse("");
            throw new BookingValidationException(BookingValidationException.Reason.ROOM_BUSY,
                "Комната %s занята с учётом буфера %d мин: %s".formatted(
                    request.room(), policy.buffer().toMinutes(), details));
        }

        Booking booking = new Booking(nextId(), request.room(), request.employee(),
            request.slot(), request.purpose());
        repository.save(booking);
        return booking;
    }

    /** Отмена бронирования; отсутствующий идентификатор — контролируемая ошибка. */
    public void cancel(String id) {
        if (!repository.removeById(id)) {
            throw new BookingValidationException(BookingValidationException.Reason.NOT_FOUND,
                "Бронирование " + id + " не найдено");
        }
    }

    public Optional<Booking> find(String id) {
        return repository.findById(id);
    }

    /** Свободные интервалы комнаты в пределах рабочего дня — только чтение. */
    public List<TimeSlot> freeSlots(String room, TimeSlot workingDay) {
        List<Booking> sameRoom = repository.findByRoom(room).stream()
            .filter(booking -> booking.slot().overlaps(workingDay))
            .sorted((left, right) -> left.start().compareTo(right.start()))
            .toList();

        List<TimeSlot> result = new ArrayList<>();
        LocalDateTime cursor = workingDay.start();
        for (Booking booking : sameRoom) {
            LocalDateTime busyFrom = booking.start().minus(policy.buffer());
            if (busyFrom.isAfter(cursor)) {
                addIfBookable(result, cursor, busyFrom);
            }
            LocalDateTime busyTo = booking.end().plus(policy.buffer());
            if (busyTo.isAfter(cursor)) {
                cursor = busyTo;
            }
        }
        if (cursor.isBefore(workingDay.end())) {
            addIfBookable(result, cursor, workingDay.end());
        }
        return result;
    }

    private String nextId() {
        String candidate;
        do {
            candidate = "B-" + (++sequence);
        } while (repository.findById(candidate).isPresent());
        return candidate;
    }

    /** Окно короче минимальной длительности забронировать нельзя, поэтому не показываем. */
    private void addIfBookable(List<TimeSlot> target, LocalDateTime from, LocalDateTime to) {
        Duration length = Duration.between(from, to);
        if (policy.isDurationAllowed(length)) {
            target.add(new TimeSlot(from, to));
        }
    }
}
