package com.cinemaapp.cinema.auth;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * Mocked HTTP client tests for {@link AuthEmailGatewayService} ensuring n8n webhook headers,
 * payloads, {@code sent:true} confirmation checks, and 502/503 error mapping work without
 * sending real emails.
 */
class AuthEmailGatewayServiceTest {

    private static final String WEBHOOK_URL = "http://127.0.0.1:5678/webhook/cine-auth-email";
    private static final String WEBHOOK_SECRET = "s".repeat(32);

    @Test
    void sendsPayloadWithAuthHeaderAndAcceptsSentTrue() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AuthEmailGatewayService gateway = new AuthEmailGatewayService(
                builder.build(), WEBHOOK_URL, WEBHOOK_SECRET
        );

        server.expect(requestTo(WEBHOOK_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Cine-Auth-Key", WEBHOOK_SECRET))
                .andExpect(jsonPath("$.type").value("LOGIN_OTP"))
                .andExpect(jsonPath("$.to").value("manager@example.com"))
                .andExpect(jsonPath("$.value").value("048291"))
                .andExpect(jsonPath("$.expiresInMinutes").value(5))
                .andRespond(withSuccess("{\"sent\": true}", MediaType.APPLICATION_JSON));

        assertDoesNotThrow(() -> gateway.send(
                AuthEmailGatewayService.EmailType.LOGIN_OTP,
                "manager@example.com",
                "048291",
                5
        ));
        server.verify();
    }

    @Test
    void rejectsResponseWhenSentIsFalseWith502() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AuthEmailGatewayService gateway = new AuthEmailGatewayService(
                builder.build(), WEBHOOK_URL, WEBHOOK_SECRET
        );

        server.expect(requestTo(WEBHOOK_URL))
                .andRespond(withSuccess("{\"sent\": false}", MediaType.APPLICATION_JSON));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> gateway.send(AuthEmailGatewayService.EmailType.VERIFY_EMAIL, "m@example.com", "https://link", 30)
        );
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void mapsRestClientErrorTo503WithoutLeakingSecretOrUrl() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AuthEmailGatewayService gateway = new AuthEmailGatewayService(
                builder.build(), WEBHOOK_URL, WEBHOOK_SECRET
        );

        server.expect(requestTo(WEBHOOK_URL))
                .andRespond(withServerError());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> gateway.send(AuthEmailGatewayService.EmailType.RESET_PASSWORD, "m@example.com", "https://link", 15)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertFalse(ex.getReason().contains(WEBHOOK_SECRET));
        assertFalse(ex.getReason().contains(WEBHOOK_URL));
    }
}
