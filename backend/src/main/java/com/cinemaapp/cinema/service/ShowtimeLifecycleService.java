package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * කාලය ඉකුත් වූ (ආරම්භක වේලාව පසු වූ හෝ ආරම්භ වූ) {@code active = true} showtimes
 * ස්වයංක්‍රීයව deactivate කර Kafka catalog snapshot යාවත්කාලීන කරන Service පන්තියයි.
 *
 * <p>Scheduler එක මෙම service හි methods proxy හරහා අමතන බැවින් සෑම showtime
 * deactivation එකක්ම ස්වාධීන {@code @Transactional} transaction එකක් තුළ සිදු වී
 * commit වූ පසු {@code CatalogAfterCommitListener} මඟින් Kafka වෙත යවයි.
 */
@Service
public class ShowtimeLifecycleService {

    private static final Logger logger =
            LoggerFactory.getLogger(ShowtimeLifecycleService.class);

    private final ShowtimeRepository showtimeRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** Default Asia/Colombo clock භාවිතා කරන backward-compatible constructor එක. */
    public ShowtimeLifecycleService(
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                showtimeRepository,
                eventPublisher,
                Clock.system(TimeConfig.CINEMA_TIME_ZONE)
        );
    }

    @Autowired
    public ShowtimeLifecycleService(
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.showtimeRepository = showtimeRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * දැනට {@code active = true} ලෙස පවතින නමුත් booking වලංගු කාලය අවසන් වූ
     * ({@code currentTime >= showtimeStart}) showtimes වල IDs සොයා දෙයි.
     *
     * <p>දැනටමත් {@code active = false} rows කියවන්නේ හෝ update කරන්නේ නැත.
     */
    @Transactional(readOnly = true)
    public List<Long> findExpiredActiveShowtimeIds() {
        LocalDateTime now = LocalDateTime.now(clock);

        return showtimeRepository.findByActiveTrue()
                .stream()
                .filter(showtime -> {
                    LocalDateTime start = LocalDateTime.of(
                            showtime.getShowDate(),
                            showtime.getShowTime()
                    );
                    // currentTime < showtimeStart නොවේ නම් (start වී හෝ අවසන් වී නම්) deactivate කළ යුතුය
                    return !now.isBefore(start);
                })
                .map(Showtime::getId)
                .toList();
    }

    /**
     * තනි showtime එකක් සඳහා pessimistic lock ලබාගෙන, තවමත් {@code active = true} සහ
     * {@code currentTime >= showtimeStart} නම් පමණක් {@code active = false} ලෙස සටහන් කරයි.
     *
     * <p>වෙනත් කිසිදු field එකක් (price, showDate, showTime, totalSeats) වෙනස් නොකරයි.
     * Commit වූ පසු {@link CatalogRefreshRequestedEvent} publish කරයි.
     *
     * @param showtimeId පරීක්ෂා කළ යුතු showtime ID එක
     * @return සැබෑවටම deactivate කළේ නම් {@code true}; නැතහොත් {@code false}
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean deactivateShowtimeIfExpired(Long showtimeId) {
        if (showtimeId == null) {
            return false;
        }

        Optional<Showtime> optionalShowtime =
                showtimeRepository.findByIdForUpdate(showtimeId);

        if (optionalShowtime.isEmpty()) {
            return false;
        }

        Showtime showtime = optionalShowtime.get();

        // දැනටමත් inactive නම් නැවත update කිරීමෙන් වළකින්න
        if (!showtime.isActive()) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime start = LocalDateTime.of(
                showtime.getShowDate(),
                showtime.getShowTime()
        );

        // Lock ලබා ගැනීමට පෙර manager කෙනෙකු showtime එක අනාගත වේලාවකට වෙනස් කර ඇත්නම් නවත්වන්න
        if (now.isBefore(start)) {
            return false;
        }

        showtime.setActive(false);
        showtimeRepository.saveAndFlush(showtime);

        // Transaction commit වූ පසු CatalogAfterCommitListener හරහා cinema.catalog වෙත යවයි
        eventPublisher.publishEvent(new CatalogRefreshRequestedEvent(showtime.getId()));

        logger.info("Automatically deactivated expired showtime: id={}", showtime.getId());
        return true;
    }
}
