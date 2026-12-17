package com.gymflex.gym;

import com.gymflex.common.ApiException;
import com.gymflex.gym.domain.Facility;
import com.gymflex.gym.domain.GymSearch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GymService {

    public record NewGym(String citySlug, String name, String description, String addressLine, String pin,
                         double latitude, double longitude, BigDecimal hourlyPrice, int capacity,
                         LocalTime openTime, LocalTime closeTime, String contactPhone, Set<Facility> facilities) {}

    public record GymView(UUID id, String name, String description, String addressLine, String city, String district,
                          String state, String pin, double latitude, double longitude, BigDecimal hourlyPrice,
                          String currency, int capacity, LocalTime openTime, LocalTime closeTime,
                          Set<Facility> facilities, String contactPhone, int cancelCutoffHours,
                          GymStatus status, boolean demo, String rejectionReason, String timeZone) {}

    public record BookingProfile(UUID id, UUID ownerId, String name, boolean bookable, BigDecimal hourlyPrice,
                                 int capacity, LocalTime openTime, LocalTime closeTime, String timeZone,
                                 int cancelCutoffHours, Set<LocalDate> closures) {}

    public record CityView(Long id, String slug, String nameEn, String nameTe, String district, String state,
                           double latitude, double longitude, boolean enabled, boolean defaultCity, Set<String> pins) {}

    public record NewCity(String stateCode, String stateName, String district, String slug, String nameEn,
                          String nameTe, double latitude, double longitude, Set<String> pins) {}

    private final GymRepository gyms;
    private final CityRepository cities;
    private final StateRepository states;
    private final DistrictRepository districts;
    private final AuditRepository audit;

    GymService(GymRepository gyms, CityRepository cities, StateRepository states,
               DistrictRepository districts, AuditRepository audit) {
        this.gyms = gyms;
        this.cities = cities;
        this.states = states;
        this.districts = districts;
        this.audit = audit;
    }

    public List<GymSearch.Listing> search(String citySlug, GymSearch.Criteria criteria) {
        List<Gym> found = citySlug == null || citySlug.isBlank()
                ? gyms.findByStatusAndCityEnabledTrue(GymStatus.APPROVED)
                : gyms.findByStatusAndCitySlugAndCityEnabledTrue(GymStatus.APPROVED, citySlug);
        return GymSearch.apply(found.stream().map(g -> new GymSearch.Listing(g.getId(), g.getName(), g.getAddressLine(),
                g.getPin(), g.getLatitude(), g.getLongitude(), g.getHourlyPrice(),
                Set.copyOf(g.getFacilities()), g.isDemo(), null)).toList(), criteria);
    }

    /** Public detail. Unapproved gyms look exactly like missing ones. Contact details need a login. */
    public GymView publicView(UUID id, boolean authenticated) {
        Gym g = gyms.findById(id)
                .filter(x -> x.getStatus() == GymStatus.APPROVED && x.getCity().isEnabled())
                .orElseThrow(() -> ApiException.notFound("Gym"));
        return view(g, authenticated);
    }

    @Transactional
    public GymView submit(UUID ownerId, NewGym n) {
        City city = cities.findBySlug(n.citySlug()).filter(City::isEnabled)
                .orElseThrow(() -> ApiException.badRequest("CITY_NOT_SERVICEABLE", "GymFlex is not yet open in this city"));
        if (!city.getPins().contains(n.pin())) {
            throw ApiException.badRequest("PIN_NOT_SERVICEABLE", "This PIN code is not registered for the city");
        }
        if (n.openTime().getMinute() != 0 || n.closeTime().getMinute() != 0 || !n.closeTime().isAfter(n.openTime())) {
            throw ApiException.badRequest("INVALID_HOURS", "Use whole hours, with closing after opening");
        }
        return view(gyms.save(new Gym(ownerId, city, n)), true);
    }

    public List<GymView> ownedBy(UUID ownerId) {
        return gyms.findByOwnerIdOrderByName(ownerId).stream().map(g -> view(g, true)).toList();
    }

    public List<GymView> byStatus(GymStatus status) {
        return gyms.findByStatusOrderByName(status).stream().map(g -> view(g, true)).toList();
    }

    @Transactional
    public GymView decide(UUID adminId, UUID gymId, boolean approve, String reason) {
        Gym g = gyms.findById(gymId).orElseThrow(() -> ApiException.notFound("Gym"));
        if (g.getStatus() != GymStatus.PENDING) {
            throw ApiException.conflict("NOT_PENDING", "Only pending gyms can be approved or rejected");
        }
        g.decide(approve, reason);
        audit.save(new AuditEntry(adminId, approve ? "GYM_APPROVED" : "GYM_REJECTED", gymId.toString(), reason));
        return view(g, true);
    }

    public List<CityView> cities(boolean includeDisabled) {
        return cities.findAllByOrderByNameEn().stream()
                .filter(c -> includeDisabled || c.isEnabled()).map(GymService::cityView).toList();
    }

    @Transactional
    public CityView addCity(UUID adminId, NewCity n) {
        State state = states.findByCode(n.stateCode())
                .orElseGet(() -> states.save(new State(n.stateCode(), n.stateName())));
        District district = districts.findByStateAndName(state, n.district())
                .orElseGet(() -> districts.save(new District(state, n.district())));
        City city = cities.save(new City(district, n.slug(), n.nameEn(), n.nameTe(),
                n.latitude(), n.longitude(), n.pins()));
        audit.save(new AuditEntry(adminId, "CITY_ADDED", n.slug(), null));
        return cityView(city);
    }

    @Transactional
    public CityView setCityEnabled(UUID adminId, Long cityId, boolean enabled) {
        City city = cities.findById(cityId).orElseThrow(() -> ApiException.notFound("City"));
        city.setEnabled(enabled);
        audit.save(new AuditEntry(adminId, enabled ? "CITY_ENABLED" : "CITY_DISABLED", city.getSlug(), null));
        return cityView(city);
    }

    @Transactional
    public CityView addPins(UUID adminId, Long cityId, Set<String> pins) {
        City city = cities.findById(cityId).orElseThrow(() -> ApiException.notFound("City"));
        city.getPins().addAll(pins);
        audit.save(new AuditEntry(adminId, "CITY_PINS_ADDED", city.getSlug(), String.join(",", pins)));
        return cityView(city);
    }

    public List<AuditEntry> recentAudit() {
        return audit.findTop100ByOrderByIdDesc();
    }

    public BookingProfile bookingProfile(UUID id) {
        Gym g = gyms.findById(id).orElseThrow(() -> ApiException.notFound("Gym"));
        return new BookingProfile(g.getId(), g.getOwnerId(), g.getName(),
                g.getStatus() == GymStatus.APPROVED && g.getCity().isEnabled(), g.getHourlyPrice(), g.getCapacity(),
                g.getOpenTime(), g.getCloseTime(), g.getCity().getTimeZone(), g.getCancelCutoffHours(),
                Set.copyOf(g.getClosures()));
    }

    private static GymView view(Gym g, boolean includeContact) {
        City c = g.getCity();
        return new GymView(g.getId(), g.getName(), g.getDescription(), g.getAddressLine(), c.getNameEn(),
                c.getDistrict().getName(), c.getDistrict().getState().getName(), g.getPin(), g.getLatitude(),
                g.getLongitude(), g.getHourlyPrice(), "INR", g.getCapacity(), g.getOpenTime(), g.getCloseTime(),
                Set.copyOf(g.getFacilities()), includeContact ? g.getContactPhone() : null,
                g.getCancelCutoffHours(), g.getStatus(), g.isDemo(), g.getRejectionReason(), c.getTimeZone());
    }

    private static CityView cityView(City c) {
        return new CityView(c.getId(), c.getSlug(), c.getNameEn(), c.getNameTe(), c.getDistrict().getName(),
                c.getDistrict().getState().getName(), c.getLatitude(), c.getLongitude(), c.isEnabled(),
                c.isDefaultCity(), new TreeSet<>(c.getPins()));
    }
}
