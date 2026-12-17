package com.gymflex.gym.domain;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Filtering and ranking, free of framework code so it is cheap to test. In-memory filtering suits a
 * few hundred gyms per city; move to PostGIS and SQL predicates before that stops being true.
 */
public final class GymSearch {
    private GymSearch() {}

    public record Listing(UUID id, String name, String addressLine, String pin, double latitude, double longitude,
                          BigDecimal hourlyPrice, Set<Facility> facilities, boolean demo, Double distanceKm) {}

    public record Criteria(String text, String pin, BigDecimal maxPrice, Set<Facility> facilities,
                           Double latitude, Double longitude, Double radiusKm, String sort) {}

    public static List<Listing> apply(List<Listing> all, Criteria c) {
        boolean located = c.latitude() != null && c.longitude() != null;
        Comparator<Listing> byName = Comparator.comparing(Listing::name);
        Comparator<Listing> order = switch (c.sort() == null ? "" : c.sort()) {
            case "price" -> Comparator.comparing(Listing::hourlyPrice).thenComparing(byName);
            case "distance" -> located
                    ? Comparator.comparing(Listing::distanceKm).thenComparing(byName) : byName;
            default -> byName;
        };
        return all.stream()
                .map(l -> located ? withDistance(l, c.latitude(), c.longitude()) : l)
                .filter(l -> c.pin() == null || c.pin().isBlank() || l.pin().equals(c.pin().trim()))
                .filter(l -> c.maxPrice() == null || l.hourlyPrice().compareTo(c.maxPrice()) <= 0)
                .filter(l -> c.facilities() == null || l.facilities().containsAll(c.facilities()))
                .filter(l -> matches(l, c.text()))
                .filter(l -> !located || c.radiusKm() == null || l.distanceKm() <= c.radiusKm())
                .sorted(order)
                .toList();
    }

    private static boolean matches(Listing l, String text) {
        if (text == null || text.isBlank()) return true;
        String needle = text.trim().toLowerCase(Locale.ROOT);
        return l.name().toLowerCase(Locale.ROOT).contains(needle)
                || l.addressLine().toLowerCase(Locale.ROOT).contains(needle);
    }

    private static Listing withDistance(Listing l, double lat, double lon) {
        double km = Math.round(distanceKm(lat, lon, l.latitude(), l.longitude()) * 10) / 10.0;
        return new Listing(l.id(), l.name(), l.addressLine(), l.pin(), l.latitude(), l.longitude(),
                l.hourlyPrice(), l.facilities(), l.demo(), km);
    }

    /** Haversine great-circle distance. */
    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1), dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 6371.0 * 2 * Math.asin(Math.sqrt(a));
    }
}
