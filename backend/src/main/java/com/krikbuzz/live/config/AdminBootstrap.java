package com.krikbuzz.live.config;

import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Optionally creates an initial ADMIN account using environment variables.
 * Public signup never allows self-assigning ADMIN.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(
            AppProperties appProperties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.appProperties = appProperties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.AdminBootstrapProperties cfg = appProperties.getAdminBootstrap();
        String email = cfg.getEmail() == null ? "" : cfg.getEmail().trim().toLowerCase(Locale.ROOT);
        String password = cfg.getPassword() == null ? "" : cfg.getPassword();

        if (email.isBlank() || password.isBlank()) {
            log.info("Admin bootstrap skipped: ADMIN_BOOTSTRAP_EMAIL / ADMIN_BOOTSTRAP_PASSWORD not set.");
            return;
        }

        if (password.length() < 8) {
            throw new IllegalStateException("ADMIN_BOOTSTRAP_PASSWORD must be at least 8 characters long.");
        }

        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.info("Admin bootstrap skipped: account for {} already exists.", email);
            return;
        }

        String name = (cfg.getName() == null || cfg.getName().isBlank())
                ? "Krikbuzz Admin"
                : cfg.getName().trim();

        User admin = new User(name, email, passwordEncoder.encode(password), Role.ADMIN);
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account for {}.", email);
    }
}
