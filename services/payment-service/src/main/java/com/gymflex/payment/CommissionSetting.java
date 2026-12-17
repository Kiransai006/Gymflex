package com.gymflex.payment;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "commission_settings")
public class CommissionSetting {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "rate_percent") private BigDecimal ratePercent;
    @Column(name = "set_by") private UUID setBy;
    @Column(name = "created_at") private Instant createdAt;

    protected CommissionSetting() {}

    CommissionSetting(BigDecimal ratePercent, UUID setBy) {
        this.ratePercent = ratePercent;
        this.setBy = setBy;
        this.createdAt = Instant.now();
    }

    public BigDecimal getRatePercent() { return ratePercent; }
    public UUID getSetBy() { return setBy; }
    public Instant getCreatedAt() { return createdAt; }
}
