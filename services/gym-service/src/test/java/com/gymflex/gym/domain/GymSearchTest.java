package com.gymflex.gym.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GymSearchTest {
    private static GymSearch.Listing gym(String name, String pin, String price, double lat, Facility... f) {
        return new GymSearch.Listing(UUID.randomUUID(), name, "addr", pin, lat, 81.52,
                new BigDecimal(price), Set.of(f), true, null);
    }

    private final List<GymSearch.Listing> all = List.of(
            gym("Alpha", "534201", "99.00", 16.60, Facility.CARDIO, Facility.PARKING),
            gym("Bravo", "534202", "49.00", 16.55, Facility.CARDIO));

    private static GymSearch.Criteria criteria(String pin, String max, Set<Facility> f, Double lat, Double radius, String sort) {
        return new GymSearch.Criteria(null, pin, max == null ? null : new BigDecimal(max), f,
                lat, lat == null ? null : 81.52, radius, sort);
    }

    private List<String> names(GymSearch.Criteria c) {
        return GymSearch.apply(all, c).stream().map(GymSearch.Listing::name).toList();
    }

    @Test void filtersByPinAndPrice() {
        assertEquals(List.of("Alpha"), names(criteria("534201", null, null, null, null, null)));
        assertEquals(List.of("Bravo"), names(criteria(null, "49", null, null, null, null)));
    }

    @Test void requiresEveryRequestedFacility() {
        assertEquals(List.of("Alpha"), names(criteria(null, null, Set.of(Facility.CARDIO, Facility.PARKING), null, null, null)));
    }

    @Test void sortsAndLimitsByDistance() {
        assertEquals(List.of("Bravo", "Alpha"), names(criteria(null, null, null, 16.5449, null, "distance")));
        assertEquals(List.of("Bravo"), names(criteria(null, null, null, 16.5449, 2.0, null)));
    }

    @Test void distanceSortWithoutLocationFallsBackToName() {
        assertEquals(List.of("Alpha", "Bravo"), names(criteria(null, null, null, null, null, "distance")));
    }

    @Test void haversineMatchesKnownDistance() {
        // One degree of latitude is about 111.2 km.
        assertEquals(111.2, GymSearch.distanceKm(16, 81, 17, 81), 0.1);
    }
}
