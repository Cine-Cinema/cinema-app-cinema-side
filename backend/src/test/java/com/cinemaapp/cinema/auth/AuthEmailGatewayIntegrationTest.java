package com.cinemaapp.cinema.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@EnabledIfEnvironmentVariable(
        named = "RUN_AUTH_EMAIL_TEST",
        matches = "true"
)
class AuthEmailGatewayIntegrationTest {

    @Test
    void shouldSendLoginOtpEmail() {

        AuthEmailGatewayService gateway =
                new AuthEmailGatewayService(

                        RestClient.builder(),

                        System.getenv(
                                "N8N_AUTH_EMAIL_WEBHOOK_URL"
                        ),

                        System.getenv(
                                "N8N_AUTH_EMAIL_WEBHOOK_SECRET"
                        )
                );

        assertDoesNotThrow(() ->

                gateway.send(

                        AuthEmailGatewayService
                                .EmailType.LOGIN_OTP,

                        System.getenv("AUTH_TEST_EMAIL"),

                        "123456",

                        5
                )
        );
    }
}