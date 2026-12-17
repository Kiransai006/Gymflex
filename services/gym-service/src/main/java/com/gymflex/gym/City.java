package com.gymflex.gym;

import jakarta.persistence.*;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "cities")
public class City {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "district_id") private District district;
    private String slug;
    @Column(name = "name_en") private String nameEn;
    @Column(name = "name_te") private String nameTe;
    private double latitude;
    private double longitude;
    @Column(name = "time_zone") private String timeZone;
    private boolean enabled;
    @Column(name = "is_default") private boolean defaultCity;
    @ElementCollection
    @CollectionTable(name = "postal_codes", joinColumns = @JoinColumn(name = "city_id"))
    @Column(name = "pin")
    private Set<String> pins = new LinkedHashSet<>();

    protected City() {}

    City(District district, String slug, String nameEn, String nameTe, double latitude, double longitude, Set<String> pins) {
        this.district = district;
        this.slug = slug;
        this.nameEn = nameEn;
        this.nameTe = nameTe;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timeZone = "Asia/Kolkata";
        this.pins.addAll(pins);
    }

    public Long getId() { return id; }
    public District getDistrict() { return district; }
    public String getSlug() { return slug; }
    public String getNameEn() { return nameEn; }
    public String getNameTe() { return nameTe; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getTimeZone() { return timeZone; }
    public boolean isEnabled() { return enabled; }
    public boolean isDefaultCity() { return defaultCity; }
    public Set<String> getPins() { return pins; }
    void setEnabled(boolean enabled) { this.enabled = enabled; }
}
