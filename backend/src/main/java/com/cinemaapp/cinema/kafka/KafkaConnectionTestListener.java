package com.cinemaapp.cinema.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Development-පමණක් ({@code @Profile("dev")}) Kafka test listener පන්තිය.
 *
 * <p>Cinema backend එකට shared Kafka broker වෙතින් පණිවිඩ ලැබෙන බව තහවුරු කිරීමට
 * {@code cine.connection-test} topic එකට පමණක් සවන් දෙයි; DB හෝ bookings වෙනස් නොකරයි.
 */
@Component
@Profile("dev")
public class KafkaConnectionTestListener {

    private static final Logger logger =
            LoggerFactory.getLogger(KafkaConnectionTestListener.class);

    /**
     * Automatically executes when a Kafka test message arrives.
     *
     * @param message The text received from Kafka.
     */
    @KafkaListener(
            topics = "cine.connection-test",
            groupId = "cinema-dev-connection-test-v1"
    )
    public void receiveMessage(String message) {

        logger.info(
                "KAFKA TEST MESSAGE RECEIVED: {}",
                message
        );
    }
}