package com.cinemaapp.cinema.exception;

import com.cinemaapp.cinema.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Servlet filters (උදා: {@code JwtAuthenticationFilter}) සහ Spring Security handlers
 * තුළදී ඇතිවන 401/403 දෝෂ JSON {@link ApiErrorResponse} ලෙස HTTP ප්‍රතිචාරයට ලියන utility class එකයි.
 *
 * <p>{@link GlobalExceptionHandler} වෙත ළඟා වීමට පෙර Security filter chain එකේදී දෝෂ
 * සිදුවන නිසා මෙම වෙනම writer එක අවශ්‍ය වේ.
 */
@Component
public class ApiErrorResponseWriter {

    private final ObjectMapper objectMapper;

    public ApiErrorResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Serializes a standardized error payload as UTF-8 JSON into the HTTP response.
     *
     * @param request  the current HTTP request (used to record the failing URI path)
     * @param response the HTTP response to populate
     * @param status   HTTP status code and reason phrase to return (e.g. 401 or 403)
     * @param message  human-readable explanation of the error
     * @throws IOException if writing JSON to the response output stream fails
     */
    public void writeError(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String message
    ) throws IOException {

        ApiErrorResponse error = new ApiErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI()
        );

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        objectMapper.writeValue(response.getOutputStream(), error);
    }
}