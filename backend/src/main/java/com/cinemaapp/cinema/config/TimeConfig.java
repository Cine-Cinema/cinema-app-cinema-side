package com.cinemaapp.cinema.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * සිනමා ශාලාවේ වේලා කලාපය (Asia/Colombo) මත පදනම් වූ {@link Clock} bean එක සපයන Configuration පන්තියයි.
 *
 * <p>Services වලදී {@code LocalDateTime.now(clock)} භාවිතා කිරීමෙන්:
 * <ul>
 *   <li>Server එකේ system timezone එක UTC හෝ වෙනත් කලාපයක තිබුණද සෑම විටම ශ්‍රී ලංකා වේලාව ලැබේ.</li>
 *   <li>Unit tests වලදී fixed clock එකක් ලබා දී midnight-crossing සහ expired showtimes පරීක්ෂා කළ හැක.</li>
 * </ul>
 */
@Configuration
public class TimeConfig {

    /** සිනමා ශාලාව ක්‍රියාත්මක වන නිල වේලා කලාපය. */
    public static final ZoneId CINEMA_TIME_ZONE = ZoneId.of("Asia/Colombo");

    /**
     * Asia/Colombo වේලා කලාපය සඳහා පද්ධති {@link Clock} bean එක නිර්මාණය කරයි.
     *
     * @return Asia/Colombo system clock
     */
    @Bean
    public Clock cinemaClock() {
        return Clock.system(CINEMA_TIME_ZONE);
    }
}
