package com.gymflex.gym;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_log")
public class AuditEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "actor_id") private UUID actorId;
    private String action;
    private String target;
    private String detail;
    @Column(name = "created_at") private Instant createdAt;

    protected AuditEntry() {}

    AuditEntry(UUID actorId, String action, String target, String detail) {
        this.actorId = actorId;
        this.action = action;
        this.target = target;
        this.detail = detail;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public UUID getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getTarget() { return target; }
    public String getDetail() { return detail; }
    public Instant getCreatedAt() { return createdAt; }
}
