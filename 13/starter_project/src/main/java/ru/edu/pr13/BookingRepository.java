package ru.edu.pr13;

import java.util.List;
import java.util.Optional;

/**
 * Хранилище бронирований.
 *
 * Интерфейс намеренно не содержит методов проверки пересечений:
 * репозиторий только хранит и отдаёт данные, а правила живут в сервисе.
 * Поэтому {@code isAvailable} реализуется без изменения репозитория.
 */
public interface BookingRepository {

    List<Booking> findAll();

    List<Booking> findByRoom(String room);

    Optional<Booking> findById(String id);

    void save(Booking booking);

    boolean removeById(String id);

    int size();
}
