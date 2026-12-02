package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.ReservationArchive;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repository interface for reading and saving archived reservation and payment history
 * ({@code reservation_archive}) from permanently deleted showtimes or movies.
 */
public interface ReservationArchiveRepository
        extends JpaRepository<ReservationArchive, String> {

    List<ReservationArchive> findAllByOrderByArchivedAtDesc();
}
