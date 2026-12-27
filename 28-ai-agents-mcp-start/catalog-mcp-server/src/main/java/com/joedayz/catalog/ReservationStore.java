package com.joedayz.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

import com.joedayz.catalog.Reservation.Status;

import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ReservationStore {

    private final AtomicLong sequence = new AtomicLong();
    private final Map<Long, Reservation> reservations = new ConcurrentSkipListMap<>();

    public Reservation request(String courseCode, String student) {
        Reservation reservation = new Reservation(sequence.incrementAndGet(), courseCode, student, Status.PENDING);
        reservations.put(reservation.id(), reservation);
        return reservation;
    }

    public Optional<Reservation> approve(long id) {
        return Optional.ofNullable(reservations.computeIfPresent(id, (key, reservation) -> reservation.approve()));
    }

    public Collection<Reservation> all() {
        return reservations.values();
    }
}
