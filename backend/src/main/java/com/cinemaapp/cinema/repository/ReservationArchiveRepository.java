package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.ReservationArchive;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * ස්ථිරව මකා දැමූ showtimes/movies වල ආරක්ෂා කළ reservation සහ payment ඉතිහාසය
 * ({@code reservation_archive}) කියවීමට හා සුරැකීමට ඇති Repository interface එකයි.
 */
public interface ReservationArchiveRepository
        extends JpaRepository<ReservationArchive, String> {

    List<ReservationArchive> findAllByOrderByArchivedAtDesc();
}
