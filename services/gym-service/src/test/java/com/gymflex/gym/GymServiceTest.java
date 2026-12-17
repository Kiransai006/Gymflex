package com.gymflex.gym;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gymflex.common.ApiException;
import com.gymflex.gym.domain.Facility;
import com.gymflex.gym.domain.GymSearch;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class GymServiceTest {
    @Mock GymRepository gyms;
    @Mock CityRepository cities;
    @Mock StateRepository states;
    @Mock DistrictRepository districts;
    @Mock AuditRepository audit;

    private GymService service;

    @BeforeEach
    void setUp() {
        service = new GymService(gyms, cities, states, districts, audit);
    }

    @Test
    void searchUsesApprovedGymsAndMapsListings() {
        City city = city(Set.of("534201"));
        Gym gym = new Gym(UUID.randomUUID(), city, newGym());
        gym.decide(true, null);
        when(gyms.findByStatusAndCitySlugAndCityEnabledTrue(GymStatus.APPROVED, "bhimavaram"))
                .thenReturn(List.of(gym));

        List<GymSearch.Listing> result = service.search("bhimavaram",
                new GymSearch.Criteria(null, null, null, null, null, null, null, null));

        assertEquals(1, result.size());
        assertEquals("Fit Center", result.get(0).name());
        verify(gyms).findByStatusAndCitySlugAndCityEnabledTrue(GymStatus.APPROVED, "bhimavaram");
    }

    @Test
    void submitRejectsPinOutsideTheEnabledCity() {
        City city = city(Set.of("534201"));
        when(cities.findBySlug("bhimavaram")).thenReturn(Optional.of(city));
        GymService.NewGym request = newGymWithPin("534202");

        ApiException error = assertThrows(ApiException.class, () -> service.submit(UUID.randomUUID(), request));

        assertEquals("PIN_NOT_SERVICEABLE", error.code());
        assertEquals(HttpStatus.BAD_REQUEST, error.status());
    }

    @Test
    void submitCreatesPendingGymAndReturnsContactToOwner() {
        City city = city(Set.of("534201"));
        when(cities.findBySlug("bhimavaram")).thenReturn(Optional.of(city));
        when(gyms.save(any(Gym.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GymService.GymView view = service.submit(UUID.randomUUID(), newGym());

        assertEquals(GymStatus.PENDING, view.status());
        assertEquals("+919876543210", view.contactPhone());
        assertEquals("Fit Center", view.name());
    }

    @Test
    void publicViewDoesNotExposeContactDetails() {
        City city = city(Set.of("534201"));
        Gym gym = new Gym(UUID.randomUUID(), city, newGym());
        gym.decide(true, null);
        when(gyms.findById(gym.getId())).thenReturn(Optional.of(gym));

        GymService.GymView view = service.publicView(gym.getId(), false);

        assertNull(view.contactPhone());
        assertEquals(GymStatus.APPROVED, view.status());
    }

    @Test
    void decidingPendingGymUpdatesStatusAndWritesAuditRecord() {
        City city = city(Set.of("534201"));
        Gym gym = new Gym(UUID.randomUUID(), city, newGym());
        when(gyms.findById(gym.getId())).thenReturn(Optional.of(gym));

        GymService.GymView view = service.decide(UUID.randomUUID(), gym.getId(), false, "Needs more details");

        assertEquals(GymStatus.REJECTED, view.status());
        assertEquals("Needs more details", view.rejectionReason());
        verify(audit).save(any(AuditEntry.class));
    }

    @Test
    void cityListingExcludesDisabledCitiesUnlessRequested() {
        City enabled = city(Set.of("534201"));
        City disabled = city(Set.of("534202"));
        disabled.setEnabled(false);
        when(cities.findAllByOrderByNameEn()).thenReturn(List.of(enabled, disabled));

        assertEquals(1, service.cities(false).size());
        assertEquals(2, service.cities(true).size());
    }

    @Test
    void addCityReusesExistingStateAndDistrictAndRecordsAudit() {
        State state = new State("AP", "Andhra Pradesh");
        District district = new District(state, "West Godavari");
        when(states.findByCode("AP")).thenReturn(Optional.of(state));
        when(districts.findByStateAndName(state, "West Godavari")).thenReturn(Optional.of(district));
        when(cities.save(any(City.class))).thenAnswer(invocation -> invocation.getArgument(0));
        GymService.NewCity request = new GymService.NewCity("AP", "Andhra Pradesh", "West Godavari",
                "bhimavaram", "Bhimavaram", "Bhimavaram", 16.54, 81.52, Set.of("534201"));

        GymService.CityView view = service.addCity(UUID.randomUUID(), request);

        assertEquals("bhimavaram", view.slug());
        assertEquals("Bhimavaram", view.nameEn());
        assertEquals(Set.of("534201"), view.pins());
        verify(audit).save(any(AuditEntry.class));
    }

    @Test
    void addPinsUpdatesTheServiceablePostalCodes() {
        City city = city(Set.of("534201"));
        when(cities.findById(1L)).thenReturn(Optional.of(city));

        GymService.CityView view = service.addPins(UUID.randomUUID(), 1L, Set.of("534202"));

        assertEquals(Set.of("534201", "534202"), view.pins());
        verify(audit).save(any(AuditEntry.class));
    }

    @Test
    void bookingProfileMarksPendingGymsAsNotBookable() {
        Gym gym = new Gym(UUID.randomUUID(), city(Set.of("534201")), newGym());
        when(gyms.findById(gym.getId())).thenReturn(Optional.of(gym));

        GymService.BookingProfile profile = service.bookingProfile(gym.getId());

        assertFalse(profile.bookable());
        assertEquals("Asia/Kolkata", profile.timeZone());
    }

    @Test
    void cannotDecideGymThatIsNoLongerPending() {
        Gym gym = new Gym(UUID.randomUUID(), city(Set.of("534201")), newGym());
        gym.decide(true, null);
        when(gyms.findById(gym.getId())).thenReturn(Optional.of(gym));

        ApiException error = assertThrows(ApiException.class,
                () -> service.decide(UUID.randomUUID(), gym.getId(), false, "Changed mind"));

        assertEquals("NOT_PENDING", error.code());
    }

    private static GymService.NewGym newGym() {
        return newGymWithPin("534201");
    }

    private static GymService.NewGym newGymWithPin(String pin) {
        return new GymService.NewGym("bhimavaram", " Fit Center ", " Description ", " Main Road ", pin,
                16.54, 81.52, new BigDecimal("100.00"), 4, LocalTime.of(5, 0), LocalTime.of(22, 0),
                "+919876543210", Set.of(Facility.CARDIO));
    }

    private static City city(Set<String> pins) {
        State state = new State("AP", "Andhra Pradesh");
        District district = new District(state, "West Godavari");
        City city = new City(district, "bhimavaram", "Bhimavaram", "భీమవరం", 16.54, 81.52, pins);
        city.setEnabled(true);
        return city;
    }
}
