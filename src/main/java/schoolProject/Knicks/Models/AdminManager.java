package schoolProject.Knicks.Models;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AdminManager {

    public static final String DEFAULT_USERNAME = "admin";
    public static final String DEFAULT_PASSWORD = "admin123";

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @Autowired
    public AdminRepo adminRepo;

    public void seedDefaultAdmin() {
        if (adminRepo.count() == 0) {
            adminRepo.save(Admin.builder()
                    .username(DEFAULT_USERNAME)
                    .password(PASSWORD_ENCODER.encode(DEFAULT_PASSWORD))
                    .build());
            return;
        }

        // Older databases stored passwords in plain text; upgrade them once.
        for (Admin admin : adminRepo.findAll()) {
            String stored = admin.getPassword();
            if (stored != null && !stored.isBlank() && !stored.startsWith("$2")) {
                admin.setPassword(PASSWORD_ENCODER.encode(stored));
                adminRepo.save(admin);
            }
        }
    }

    public boolean authenticate(String username, String password) {
        if (username == null || password == null) {
            return false;
        }
        return adminRepo.findByUsername(username.trim())
                .map(admin -> PASSWORD_ENCODER.matches(password, admin.getPassword()))
                .orElse(false);
    }
}
