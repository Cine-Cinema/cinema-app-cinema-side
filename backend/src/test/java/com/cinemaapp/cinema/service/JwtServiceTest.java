package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtServiceTest {

    private CinemaRepository cinemaRepository;

    private JwtService jwtService;

    private Cinema cinema;


    @BeforeEach
    void setUp() {

        cinemaRepository =
                mock(CinemaRepository.class);


        String testSecret = Base64

                .getEncoder()

                .encodeToString(new byte[32]);


        jwtService = new JwtService(

                testSecret,

                3_600_000L,

                cinemaRepository
        );


        cinema = new Cinema();

        cinema.setEmailVerified(true);

        cinema.setAuthVersion(0L);


        when(cinemaRepository.findById(1L))

                .thenReturn(Optional.of(cinema));
    }


    @Test
    void acceptsJwtWithMatchingAuthVersion() {

        String token =
                jwtService.generateToken(1L, 0L);

        assertEquals(

                1L,

                jwtService.extractCinemaId(token)
        );
    }


    @Test
    void rejectsJwtAfterPasswordReset() {

        String oldToken =
                jwtService.generateToken(1L, 0L);


        // Simulate password reset.

        cinema.setAuthVersion(1L);


        assertThrows(

                IllegalArgumentException.class,

                () -> jwtService.extractCinemaId(
                        oldToken
                )
        );
    }


    @Test
    void acceptsNewJwtAfterPasswordReset() {

        cinema.setAuthVersion(1L);


        String newToken =
                jwtService.generateToken(1L, 1L);


        assertEquals(

                1L,

                jwtService.extractCinemaId(newToken)
        );
    }


    @Test
    void rejectsUnverifiedAccount() {

        String token =
                jwtService.generateToken(1L, 0L);


        cinema.setEmailVerified(false);


        assertThrows(

                IllegalArgumentException.class,

                () -> jwtService.extractCinemaId(token)
        );
    }


    @Test
    void rejectsDeletedAccount() {

        String token =
                jwtService.generateToken(1L, 0L);


        when(cinemaRepository.findById(1L))

                .thenReturn(Optional.empty());


        assertThrows(

                IllegalArgumentException.class,

                () -> jwtService.extractCinemaId(token)
        );
    }
}