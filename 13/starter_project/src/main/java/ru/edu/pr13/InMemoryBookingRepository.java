package ru.edu.pr13;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Хранилище в памяти. Данные не сохраняются между запусками:
 * задача работы — правила времени, а не персистентность.
 */
public class InMemoryBookingRepository implements BookingRepository {

    private final List<Booking> bookings = new ArrayList<>();

    @Override
    public List<Booking> findAll() {
        return List.copyOf(bookings);
    }

    @Override
    public List<Booking> findByRoom(String room) {
        if (room == null || room.isBlank()) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Не указана переговорная комната для поиска");
        }
        return bookings.stream().filter(booking -> booking.sameRoom(room)).toList();
    }

    @Override
    public Optional<Booking> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return bookings.stream().filter(booking -> booking.id().equals(id)).findFirst();
    }

    @Override
    public void save(Booking booking) {
        if (booking == null) {
            throw new BookingValidationException(BookingValidationException.Reason.EMPTY_VALUE,
                "Нечего сохранять: бронирование не задано");
        }
        if (findById(booking.id()).isPresent()) {
            throw new BookingValidationException(BookingValidationException.Reason.DUPLICATE_ID,
                "Бронирование с идентификатором " + booking.id() + " уже существует");
        }
        bookings.add(booking);
    }

    @Override
    public boolean removeById(String id) {
        return bookings.removeIf(booking -> booking.id().equals(id));
    }

    @Override
    public int size() {
        return bookings.size();
    }
}
