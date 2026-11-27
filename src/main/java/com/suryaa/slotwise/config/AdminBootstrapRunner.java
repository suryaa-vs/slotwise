
package com.suryaa.slotwise.config;

import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Component
@ConditionalOnProperty(
        name = "app.bootstrap-admin.enabled",
        havingValue = "true"
)
public class AdminBootstrapRunner implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap-admin.name:}")
    private String adminName;

    @Value("${app.bootstrap-admin.email:}")
    private String adminEmail;

    @Value("${app.bootstrap-admin.password:}")
    private String adminPassword;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {

        boolean nameProvided = StringUtils.hasText(adminName);
        boolean emailProvided = StringUtils.hasText(adminEmail);
        boolean passwordProvided = StringUtils.hasText(adminPassword);

        if (!nameProvided && !emailProvided && !passwordProvided) {
            System.out.println(
                    "Admin bootstrap skipped: credentials not configured."
            );
            return;
        }

        if (!nameProvided || !emailProvided || !passwordProvided) {
            throw new IllegalStateException(
                    "All admin bootstrap properties must be configured."
            );
        }

        if (adminPassword.length() < 12) {
            throw new IllegalStateException(
                    "Bootstrap admin password must contain at least 12 characters."
            );
        }

        var existingUser = userRepository.findByEmail(adminEmail);

        if (existingUser.isPresent()) {
            if (existingUser.get().getRole() != Role.ADMIN) {
                throw new IllegalStateException(
                        "Configured admin email already belongs to a non-admin user."
                );
            }

            System.out.println("Admin account already exists.");
            return;
        }

        User admin = new User();
        admin.setFullName(adminName);
        admin.setEmail(adminEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);

        userRepository.save(admin);

        System.out.println(
                "Bootstrap admin account created successfully."
        );
    }
}
