package com.gymflex.auth;

import com.gymflex.auth.domain.LockoutPolicy;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id private UUID id;
    private String email;
    @Column(name = "password_hash") private String passwordHash;
    @Column(name = "full_name") private String fullName;
    private String phone;
    @Enumerated(EnumType.STRING) private Role role;
    private String status;
    @Column(name = "failed_attempts") private int failedAttempts;
    @Column(name = "locked_until") private Instant lockedUntil;
    @Column(name = "created_at") private Instant createdAt;

    protected User() {}

    public User(UUID id, String email, String passwordHash, String fullName, String phone, Role role) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phone = phone;
        this.role = role;
        this.status = "ACTIVE";
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public boolean isActive() { return "ACTIVE".equals(status); }
    public LockoutPolicy.State lockState() { return new LockoutPolicy.State(failedAttempts, lockedUntil); }
    public void apply(LockoutPolicy.State s) {
        this.failedAttempts = s.failedAttempts();
        this.lockedUntil = s.lockedUntil();
    }
}
