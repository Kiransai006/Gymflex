package com.gymflex.gym;

import com.gymflex.common.SecuritySupport;
import com.gymflex.gym.domain.Facility;
import com.gymflex.gym.domain.GymSearch;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
class GymController {

    record GymRequest(@NotBlank String citySlug,
                      @NotBlank @Size(max = 120) String name,
                      @NotBlank @Size(max = 2000) String description,
                      @NotBlank @Size(max = 300) String addressLine,
                      @NotBlank @Pattern(regexp = "^[1-9][0-9]{5}$") String pin,
                      @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                      @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
                      @NotNull @DecimalMin("1.00") @Digits(integer = 8, fraction = 2) BigDecimal hourlyPrice,
                      @Min(1) @Max(500) int capacity,
                      @NotNull LocalTime openTime,
                      @NotNull LocalTime closeTime,
                      @Pattern(regexp = "^\\+?[0-9]{10,15}$") String contactPhone,
                      @NotNull Set<Facility> facilities) {}

    record Decision(boolean approve, @Size(max = 500) String reason) {}

    record CityRequest(@NotBlank @Pattern(regexp = "^[A-Z]{2,5}$") String stateCode,
                       @NotBlank @Size(max = 100) String stateName,
                       @NotBlank @Size(max = 100) String district,
                       @NotBlank @Pattern(regexp = "^[a-z0-9-]{2,100}$") String slug,
                       @NotBlank @Size(max = 100) String nameEn,
                       @Size(max = 100) String nameTe,
                       @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                       @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
                       @NotEmpty Set<@Pattern(regexp = "^[1-9][0-9]{5}$") String> pins) {}

    record Enabled(boolean enabled) {}

    record Pins(@NotEmpty Set<@Pattern(regexp = "^[1-9][0-9]{5}$") String> pins) {}

    private final GymService service;

    GymController(GymService service) {
        this.service = service;
    }

    @GetMapping("/api/gyms")
    List<GymSearch.Listing> search(@RequestParam(required = false) String city,
                                   @RequestParam(required = false) String q,
                                   @RequestParam(required = false) String pin,
                                   @RequestParam(required = false) BigDecimal maxPrice,
                                   @RequestParam(required = false) Set<Facility> facility,
                                   @RequestParam(required = false) Double lat,
                                   @RequestParam(required = false) Double lon,
                                   @RequestParam(required = false) Double radiusKm,
                                   @RequestParam(required = false) String sort) {
        return service.search(city, new GymSearch.Criteria(q, pin, maxPrice, facility, lat, lon, radiusKm, sort));
    }

    @GetMapping("/api/gyms/{id}")
    GymService.GymView detail(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.publicView(id, jwt != null);
    }

    @GetMapping("/api/facilities")
    Facility[] facilities() {
        return Facility.values();
    }

    @GetMapping("/api/locations/cities")
    List<GymService.CityView> cities() {
        return service.cities(false);
    }

    @PostMapping("/api/owner/gyms")
    @ResponseStatus(HttpStatus.CREATED)
    GymService.GymView submit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GymRequest r) {
        return service.submit(SecuritySupport.userId(jwt), new GymService.NewGym(r.citySlug(), r.name(),
                r.description(), r.addressLine(), r.pin(), r.latitude(), r.longitude(), r.hourlyPrice(),
                r.capacity(), r.openTime(), r.closeTime(), r.contactPhone(), r.facilities()));
    }

    @GetMapping("/api/owner/gyms")
    List<GymService.GymView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.ownedBy(SecuritySupport.userId(jwt));
    }

    @GetMapping("/api/admin/gyms")
    List<GymService.GymView> queue(@RequestParam(defaultValue = "PENDING") GymStatus status) {
        return service.byStatus(status);
    }

    @PostMapping("/api/admin/gyms/{id}/decision")
    GymService.GymView decide(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody Decision d) {
        return service.decide(SecuritySupport.userId(jwt), id, d.approve(), d.reason());
    }

    @GetMapping("/api/admin/locations/cities")
    List<GymService.CityView> allCities() {
        return service.cities(true);
    }

    @PostMapping("/api/admin/locations/cities")
    @ResponseStatus(HttpStatus.CREATED)
    GymService.CityView addCity(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CityRequest r) {
        return service.addCity(SecuritySupport.userId(jwt), new GymService.NewCity(r.stateCode(), r.stateName(),
                r.district(), r.slug(), r.nameEn(), r.nameTe(), r.latitude(), r.longitude(), r.pins()));
    }

    @PatchMapping("/api/admin/locations/cities/{id}")
    GymService.CityView enableCity(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @RequestBody Enabled body) {
        return service.setCityEnabled(SecuritySupport.userId(jwt), id, body.enabled());
    }

    @PostMapping("/api/admin/locations/cities/{id}/pins")
    GymService.CityView addPins(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody Pins body) {
        return service.addPins(SecuritySupport.userId(jwt), id, body.pins());
    }

    @GetMapping("/api/admin/audit")
    List<AuditEntry> audit() {
        return service.recentAudit();
    }

    @GetMapping("/internal/gyms/{id}/booking-profile")
    GymService.BookingProfile bookingProfile(@PathVariable UUID id) {
        return service.bookingProfile(id);
    }
}
