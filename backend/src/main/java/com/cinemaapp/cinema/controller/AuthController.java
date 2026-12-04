package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.auth.AuthRateLimiter;
import com.cinemaapp.cinema.dto.CinemaResponse;
import com.cinemaapp.cinema.dto.RegisterRequest;
import com.cinemaapp.cinema.dto.LoginRequest;
import com.cinemaapp.cinema.dto.LoginResponse;
import com.cinemaapp.cinema.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    private final AuthRateLimiter authRateLimiter;


    public AuthController(

            AuthService authService,

            AuthRateLimiter authRateLimiter

    ) {

        this.authService = authService;

        this.authRateLimiter = authRateLimiter;
    }


    // Registration endpoint.

    @PostMapping("/register")
    public ResponseEntity<CinemaResponse> register(

            @Valid @RequestBody RegisterRequest request

    ) {

        CinemaResponse response =
                authService.register(request);

        return ResponseEntity

                .status(HttpStatus.CREATED)

                .body(response);
    }


    // Login endpoint with rate limiting.

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(

            @Valid @RequestBody LoginRequest request,

            HttpServletRequest httpRequest

    ) {

        // Check rate limits before checking credentials.

        authRateLimiter.checkLogin(

                request.getEmail(),

                httpRequest.getRemoteAddr()

        );


        // Continue normal authentication.

        LoginResponse response =
                authService.login(request);

        return ResponseEntity.ok(response);
    }
}