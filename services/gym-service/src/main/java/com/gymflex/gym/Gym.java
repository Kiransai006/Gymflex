package com.gymflex.gym;

import com.gymflex.gym.domain.Facility;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "gyms")
public class Gym {
    @Id private UUID id;
    @Column(name = "owner_id") private UUID ownerId;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "city_id") private City city;
    private String name;
    private String description;
    @Column(name = "address_line") private String addressLine;
    private String pin;
    private double latitude;
    private double longitude;
    @Column(name = "hourly_price") private BigDecimal hourlyPrice;
    private int capacity;
    @Column(name = "open_time") private LocalTime openTime;
    @Column(name = "close_time") private LocalTime closeTime;
    @Column(name = "contact_phone") private String contactPhone;
    @Column(name = "cancel_cutoff_hours") private int cancelCutoffHours;
    @Enumerated(EnumType.STRING) private GymStatus status;
    private boolean demo;
    @Column(name = "rejection_reason") private String rejectionReason;
    @Column(name = "created_at") private Instant createdAt;

    @ElementCollection
    @CollectionTable(name = "gym_facilities", joinColumns = @JoinColumn(name = "gym_id"))
    @Column(name = "facility") @Enumerated(EnumType.STRING)
    private Set<Facility> facilities = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "gym_closures", joinColumns = @JoinColumn(name = "gym_id"))
    @Column(name = "closed_on")
    private Set<LocalDate> closures = new HashSet<>();

    protected Gym() {}

    Gym(UUID ownerId, City city, GymService.NewGym n) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.city = city;
        this.name = n.name().trim();
        this.description = n.description().trim();
        this.addressLine = n.addressLine().trim();
        this.pin = n.pin();
        this.latitude = n.latitude();
        this.longitude = n.longitude();
        this.hourlyPrice = n.hourlyPrice();
        this.capacity = n.capacity();
        this.openTime = n.openTime();
        this.closeTime = n.closeTime();
        this.contactPhone = n.contactPhone();
        this.cancelCutoffHours = 2;
        this.status = GymStatus.PENDING;
        this.createdAt = Instant.now();
        this.facilities.addAll(n.facilities());
    }

    void decide(boolean approve, String reason) {
        this.status = approve ? GymStatus.APPROVED : GymStatus.REJECTED;
        this.rejectionReason = approve ? null : reason;
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public City getCity() { return city; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getAddressLine() { return addressLine; }
    public String getPin() { return pin; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public BigDecimal getHourlyPrice() { return hourlyPrice; }
    public int getCapacity() { return capacity; }
    public LocalTime getOpenTime() { return openTime; }
    public LocalTime getCloseTime() { return closeTime; }
    public String getContactPhone() { return contactPhone; }
    public int getCancelCutoffHours() { return cancelCutoffHours; }
    public GymStatus getStatus() { return status; }
    public boolean isDemo() { return demo; }
    public String getRejectionReason() { return rejectionReason; }
    public Set<Facility> getFacilities() { return facilities; }
    public Set<LocalDate> getClosures() { return closures; }
}
