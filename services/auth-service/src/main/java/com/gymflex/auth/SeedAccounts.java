package com.gymflex.auth;

import com.gymflex.auth.domain.PasswordRules;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first administrator, and demo users only when DEMO_PASSWORD is set. No passwords in code. */
@Component
class SeedAccounts implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String adminEmail, adminPassword, demoPassword;

    SeedAccounts(UserRepository users, PasswordEncoder passwords,
                 @Value("${gymflex.seed.admin-email}") String adminEmail,
                 @Value("${gymflex.seed.admin-password}") String adminPassword,
                 @Value("${gymflex.seed.demo-password}") String demoPassword) {
        this.users = users;
        this.passwords = passwords;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!adminEmail.isBlank()) {
            create(UUID.randomUUID(), adminEmail, adminPassword, "Platform Admin", Role.ADMIN);
        }
        if (!demoPassword.isBlank()) {
            create(UUID.fromString("00000000-0000-0000-0000-0000000000b1"),
                    "owner@demo.gymflex.test", demoPassword, "Demo Owner", Role.OWNER);
            create(UUID.fromString("00000000-0000-0000-0000-0000000000c1"),
                    "customer@demo.gymflex.test", demoPassword, "Demo Customer", Role.CUSTOMER);
        }
    }

    private void create(UUID id, String email, String password, String name, Role role) {
        if (users.existsByEmailIgnoreCase(email)) {
            return;
        }
        if (!PasswordRules.isAcceptable(password)) {
            throw new IllegalStateException("Seed password for " + role + " must be 12 to 72 bytes");
        }
        users.save(new User(id, email.toLowerCase(java.util.Locale.ROOT), passwords.encode(password), name, null, role));
    }
}
