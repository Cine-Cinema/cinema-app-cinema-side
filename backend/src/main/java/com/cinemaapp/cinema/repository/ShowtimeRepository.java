package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.Showtime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

import java.time.LocalDate;
import java.util.List;

/**
 * {@link Showtime} සඳහා Spring Data JPA repository අතුරුමුහුණත.
 *
 * <p>Showtimes ලැයිස්තුගත කිරීම සඳහා derived query methods ද, {@code reservation}
 * සහ {@code reservation_seat} වගු පරීක්ෂා කිරීම සඳහා native PostgreSQL queries ද,
 * concurrent write ගැටුම් වැළැක්වීම සඳහා pessimistic write lock method එකක් ද මෙහි අඩංගු වේ.
 */
public interface ShowtimeRepository
        extends JpaRepository<Showtime, Long> {

    /**
     * ලබා දෙන දිනයක ඇති සියලුම showtimes ආරම්භක වේලාව අනුව පිළිවෙළට ලබාගනී.
     *
     * @param showDate පරීක්ෂා කරන දිනය
     * @return {@code show_time} අනුපිළිවෙළින් showtimes ලැයිස්තුව
     */
    List<Showtime> findByShowDateOrderByShowTimeAsc(
            LocalDate showDate
    );

    /**
     * එක් චිත්‍රපටයකට අදාළ සියලුම showtimes දිනය හා වේලාව අනුව පිළිවෙළට ලබාගනී.
     *
     * @param movieId ඉලක්ක චිත්‍රපටයේ ID එක
     * @return {@code show_date}, {@code show_time} අනුපිළිවෙළින් showtimes ලැයිස්තුව
     */
    List<Showtime> findByMovieIdOrderByShowDateAscShowTimeAsc(
            Long movieId
    );

    /**
     * නිශ්චිත චිත්‍රපටයකට හා දිනයකට අදාළ showtimes ආරම්භක වේලාව අනුව ලබාගනී.
     *
     * @param movieId  චිත්‍රපට ID එක
     * @param showDate තිරගත වන දිනය
     * @return {@code show_time} අනුපිළිවෙළින් showtimes ලැයිස්තුව
     */
    List<Showtime> findByMovieIdAndShowDateOrderByShowTimeAsc(
            Long movieId,
            LocalDate showDate
    );

    /**
     * Showtime එකක් සඳහා දැනට සක්‍රිය/සම්මත bookings ({@code CONFIRMED} හෝ {@code PAID})
     * ගණන native SQL මඟින් ගණනය කරයි.
     *
     * <p>{@code REJECTED} සහ {@code CANCELLED} bookings ගණන් නොගනී. පාරිභෝගිකයන්ට
     * සක්‍රිය ටිකට්පත් ඇති විට movie, schedule, හෝ row layout වෙනස් කිරීම වැළැක්වීමට
     * (නමුත් ticket මිල වෙනම {@code updateShowtimePrice} හරහා යාවත්කාලීන කළ හැක)
     * {@code ShowtimeService} මෙය භාවිතා කරයි.
     *
     * @param showtimeId පරීක්ෂා කරන showtime ID එක
     * @return {@code CONFIRMED} හෝ {@code PAID} reservations ගණන
     */
    @Query(
            value = """
                SELECT COUNT(*)
                FROM reservation
                WHERE showtime_id = :showtimeId
                  AND status IN ('CONFIRMED', 'PAID')
                """,
            nativeQuery = true
    )
    long countCommittedReservations(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * Showtime එකක {@code CONFIRMED} හෝ {@code PAID} reservation එකකින් දැනට වෙන් කර ඇති
     * විශාලතම ආසන අංකය සොයා ගනී.
     *
     * <p>Active {@code reservation_seat} වගුව {@code reservation} සමඟ join කර, bookings නැති විට
     * {@code COALESCE(..., 0)} මඟින් {@code 0} ලබා දේ. දැනට වෙන් කර ඇති ආසන අංකයට වඩා
     * {@code totalSeats} අඩු කිරීම වැළැක්වීමට භාවිතා වේ.
     *
     * @param showtimeId showtime ID එක
     * @return වෙන් කර ඇති ඉහළම ආසන අංකය, හෝ නැත්නම් {@code 0}
     */
    @Query(
            value = """
                SELECT COALESCE(MAX(rs.seat_number), 0)
                FROM reservation_seat rs
                JOIN reservation r
                    ON r.id = rs.reservation_id
                WHERE rs.showtime_id = :showtimeId
                  AND r.status IN ('CONFIRMED', 'PAID')
                """,
            nativeQuery = true
    )
    int findHighestReservedSeat(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * Showtime එකක දැනට {@code CONFIRMED} හෝ {@code PAID} ලෙස වෙන් වී ඇති සියලුම ආසන අංක
     * ආරෝහණ පිළිවෙළට ලබා දෙයි.
     *
     * <p>Seat map සහ Kafka catalog snapshot තුළ occupied ආසන පෙන්වීම සඳහා
     * {@code REJECTED} හා {@code CANCELLED} rows ඉවත් කර {@code reservation_seat} +
     * {@code reservation} join කරයි.
     *
     * @param showtimeId showtime ID එක
     * @return වෙන් කර ඇති ආසන අංක ලැයිස්තුව (ascending)
     */
    @Query(
            value = """
                SELECT rs.seat_number
                FROM reservation_seat rs
                JOIN reservation r
                    ON r.id = rs.reservation_id
                WHERE rs.showtime_id = :showtimeId
                  AND r.showtime_id = :showtimeId
                  AND r.status IN ('CONFIRMED', 'PAID')
                ORDER BY rs.seat_number ASC
                """,
            nativeQuery = true
    )
    List<Integer> findReservedSeatNumbers(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * දැනට {@code active = true} ලෙස සටහන්ව ඇති සියලුම showtimes ලබාගනී.
     *
     * <p>{@code ShowtimeLifecycleService} මඟින් කාලය ඉකුත් වූ showtimes ස්වයංක්‍රීයව
     * deactivate කිරීමේදී දැනටමත් inactive වූ rows නැවත නැවත update කිරීම වැළැක්වීමට මෙය භාවිතා වේ.
     *
     * @return currently active showtime rows
     */
    List<Showtime> findByActiveTrue();

    /**
     * Database write lock ({@code SELECT ... FOR UPDATE}) එකක් සමඟ Showtime row එක ලබාගනී.
     *
     * <p>එකම showtime එකට එකවර පැමිණෙන seat bookings, price updates, හෝ cancellations
     * අනුක්‍රමිකව (serialized) සකසමින් race conditions හා deadlock වළක්වයි.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Showtime s WHERE s.id = :showtimeId")
    Optional<Showtime> findByIdForUpdate(
            @Param("showtimeId") Long showtimeId
    );

}