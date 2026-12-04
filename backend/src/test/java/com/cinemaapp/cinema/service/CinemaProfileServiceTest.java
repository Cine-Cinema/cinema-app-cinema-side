package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.dto.CinemaResponse;
import com.cinemaapp.cinema.dto.UpdateCinemaProfileRequest;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link CinemaProfileService} verifying read-only profile reads do not
 * acquire write locks and direct login-email edits are blocked.
 */
class CinemaProfileServiceTest {

    @Test
    void getProfileUsesNonLockingFindById() {
        CinemaRepository repo = mock(CinemaRepository.class);
        Cinema cinema = new Cinema();
        ReflectionTestUtils.setField(cinema, "id", 1L);
        cinema.setName("Cine Cinema");
        cinema.setAddress("Colombo");
        cinema.setEmail("manager@example.com");

        when(repo.findById(1L)).thenReturn(Optional.of(cinema));

        CinemaProfileService service = new CinemaProfileService(repo);
        CinemaResponse res = service.getProfile(1L);

        assertEquals("Cine Cinema", res.getName());
        assertEquals("manager@example.com", res.getEmail());
        verify(repo).findById(1L);
        verify(repo, never()).findByIdForUpdate(any());
    }

    @Test
    void updateProfileBlocksDirectEmailChangesAndUpdatesNameAndAddress() {
        CinemaRepository repo = mock(CinemaRepository.class);
        Cinema cinema = new Cinema();
        ReflectionTestUtils.setField(cinema, "id", 1L);
        cinema.setName("Cine Cinema");
        cinema.setAddress("Old Address");
        cinema.setEmail("manager@example.com");

        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(cinema));
        when(repo.save(any(Cinema.class))).thenAnswer(inv -> inv.getArgument(0));

        CinemaProfileService service = new CinemaProfileService(repo);

        // 1. Direct email change must fail with 400
        UpdateCinemaProfileRequest emailChange = new UpdateCinemaProfileRequest();
        emailChange.setName("Cine Cinema");
        emailChange.setAddress("Colombo");
        emailChange.setEmail("attacker@example.com");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.updateProfile(1L, emailChange)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Login email cannot be changed directly", ex.getReason());

        // 2. Updating name and blanking address with matching email succeeds
        UpdateCinemaProfileRequest validUpdate = new UpdateCinemaProfileRequest();
        validUpdate.setName("  Cine Cinema Flagship  ");
        validUpdate.setAddress("   ");
        validUpdate.setEmail("MANAGER@example.com");

        CinemaResponse updated = service.updateProfile(1L, validUpdate);
        assertEquals("Cine Cinema Flagship", updated.getName());
        assertNull(updated.getAddress());
        assertEquals("manager@example.com", updated.getEmail());
    }
}
