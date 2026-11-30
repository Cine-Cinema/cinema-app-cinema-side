package com.cinemaapp.cinema.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Scheduling ({@code @Scheduled}) සක්‍රීය කරන Configuration පන්තියයි.
 *
 * <p>{@link ConditionalOnProperty} මඟින් {@code app.scheduling.enabled=false} ලෙස සැකසූ විට
 * (උදාහරණයක් ලෙස isolated tests වලදී) background schedulers අක්‍රීය කිරීමට ඉඩ සලසයි.
 * Default ලෙස ({@code matchIfMissing = true}) scheduling සක්‍රීය වේ.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "app.scheduling.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class SchedulingConfig {
}
