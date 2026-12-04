package com.cinemaapp.cinema.auth;

import org.springframework.beans.factory.annotation.Autowired;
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

/**
 * Gateway client that sends authentication email requests from Spring Boot to the local
 * n8n Gmail webhook using the {@code X-Cine-Auth-Key} shared secret header.
 *
 * <p>Called by {@link com.cinemaapp.cinema.service.AuthService} (verification &amp; login OTP)
 * and {@link PasswordResetEmailService} (password reset). Never logs secrets, OTPs, or links.
 */
@Service
public class AuthEmailGatewayService {

    private final RestClient restClient;

    private final String webhookUrl;

    private final String webhookSecret;

    /**
     * Configures the HTTP client with bounded timeouts (3s connect, 30s read) and validates
     * that the shared n8n webhook secret meets the minimum 32-character length requirement.
     */
    @Autowired
    public AuthEmailGatewayService(

            RestClient.Builder builder,

            @Value("${app.auth.email.webhook-url}")
            String webhookUrl,

            @Value("${app.auth.email.webhook-secret}")
            String webhookSecret

    ) {
        this(configureBoundedClient(builder), webhookUrl, webhookSecret);
    }

    /**
     * Package-private constructor for tests injecting a pre-built {@link RestClient}
     * (such as one bound to {@code MockRestServiceServer}).
     */
    AuthEmailGatewayService(
            RestClient restClient,
            String webhookUrl,
            String webhookSecret
    ) {
        if (webhookSecret == null || webhookSecret.length() < 32) {
            throw new IllegalStateException("Authentication email secret is too short");
        }
        this.restClient = restClient;
        this.webhookUrl = webhookUrl;
        this.webhookSecret = webhookSecret;
    }

    private static RestClient configureBoundedClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(30));
        return builder.requestFactory(factory).build();
    }

    /** Supported authentication email template types handled by the n8n workflow. */
    public enum EmailType {

        VERIFY_EMAIL,

        RESET_PASSWORD,

        LOGIN_OTP

    }

    /**
     * Posts an email dispatch request to n8n and requires {@code {"sent": true}} in response.
     *
     * @param type             email purpose ({@code VERIFY_EMAIL}, {@code RESET_PASSWORD}, or {@code LOGIN_OTP})
     * @param email            recipient manager email address
     * @param value            6-digit OTP code or full frontend action link
     * @param expiresInMinutes challenge validity duration displayed in the email body
     * @throws ResponseStatusException with HTTP 502 if n8n did not confirm {@code sent=true},
     *                                 or HTTP 503 if n8n is unreachable or timed out
     */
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


            // Only treat the email as delivered when n8n explicitly responds with {"sent": true}.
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

            // Hide internal webhook URLs and secrets from client error responses.
            throw new ResponseStatusException(

                    HttpStatus.SERVICE_UNAVAILABLE,

                    "Email service is temporarily unavailable"
            );
        }
    }
}
