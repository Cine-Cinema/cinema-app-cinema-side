package com.cinemaapp.cinema.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Map;

@Service
public class AuthEmailGatewayService {

    private final RestClient restClient;

    private final String webhookUrl;

    private final String webhookSecret;

    public AuthEmailGatewayService(

            RestClient.Builder builder,

            @Value("${app.auth.email.webhook-url}")
            String webhookUrl,

            @Value("${app.auth.email.webhook-secret}")
            String webhookSecret

    ) {

        if (webhookSecret == null ||
                webhookSecret.length() < 32) {

            throw new IllegalStateException(
                    "Authentication email secret is too short"
            );
        }

        this.webhookUrl = webhookUrl;
        this.webhookSecret = webhookSecret;

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(
                Duration.ofSeconds(3)
        );

        factory.setReadTimeout(
                Duration.ofSeconds(30)
        );

        this.restClient = builder
                .requestFactory(factory)
                .build();
    }


    public enum EmailType {

        VERIFY_EMAIL,

        RESET_PASSWORD,

        LOGIN_OTP

    }


    public void send(

            EmailType type,

            String email,

            String value,

            int expiresInMinutes

    ) {

        try {

            Map<?, ?> response = restClient.post()

                    .uri(webhookUrl)

                    .header(
                            "X-Cine-Auth-Key",
                            webhookSecret
                    )

                    .contentType(
                            MediaType.APPLICATION_JSON
                    )

                    .body(Map.of(

                            "type", type.name(),

                            "to", email,

                            "value", value,

                            "expiresInMinutes",
                            expiresInMinutes

                    ))

                    .retrieve()

                    .body(Map.class);


            if (response == null ||
                    !Boolean.TRUE.equals(
                            response.get("sent")
                    )) {

                throw new ResponseStatusException(

                        HttpStatus.BAD_GATEWAY,

                        "Authentication email could not be sent"
                );
            }

        } catch (RestClientException exception) {

            throw new ResponseStatusException(

                    HttpStatus.SERVICE_UNAVAILABLE,

                    "Email service is temporarily unavailable"
            );
        }
    }
}