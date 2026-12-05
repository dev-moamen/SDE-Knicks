package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import schoolProject.Knicks.support.AbstractParkifyTest;

class AdminManagerTest extends AbstractParkifyTest {

    @Test
    void seedsTheDefaultAdminOnlyOnceAndHashesThePassword() {
        AdminManager manager = h2db.getAdminManager();

        manager.seedDefaultAdmin();
        manager.seedDefaultAdmin();

        assertEquals(1, adminRepo.count());
        Admin admin = adminRepo.findByUsername(AdminManager.DEFAULT_USERNAME).orElseThrow();
        assertNotEquals(AdminManager.DEFAULT_PASSWORD, admin.getPassword());
        assertTrue(admin.getPassword().startsWith("$2"));
        assertTrue(new BCryptPasswordEncoder().matches(AdminManager.DEFAULT_PASSWORD, admin.getPassword()));
    }

    @Test
    void upgradesLegacyPlaintextPasswordsAndLeavesOtherRowsUntouched() {
        AdminManager manager = h2db.getAdminManager();
        Admin plaintext = adminRepo.save(Admin.builder().username("legacy").password("secret").build());
        adminRepo.save(Admin.builder().username("null-pass").password(null).build());
        adminRepo.save(Admin.builder().username("blank-pass").password("   ").build());
        String hashed = new BCryptPasswordEncoder().encode("already-hashed");
        adminRepo.save(Admin.builder().username("hashed-pass").password(hashed).build());

        manager.seedDefaultAdmin();

        Admin upgraded = adminRepo.findByUsername("legacy").orElseThrow();
        assertNotEquals("secret", upgraded.getPassword());
        assertTrue(new BCryptPasswordEncoder().matches("secret", upgraded.getPassword()));
        assertEquals(plaintext.getId(), upgraded.getId());
        assertNull(adminRepo.findByUsername("null-pass").orElseThrow().getPassword());
        assertEquals("   ", adminRepo.findByUsername("blank-pass").orElseThrow().getPassword());
        assertEquals(hashed, adminRepo.findByUsername("hashed-pass").orElseThrow().getPassword());
        assertEquals(4, adminRepo.count());
    }

    @Test
    void authenticatesTheDemoAccountAndRejectsBadCredentials() {
        AdminManager manager = h2db.getAdminManager();
        manager.seedDefaultAdmin();

        assertTrue(manager.authenticate("admin", "admin123"));
        assertTrue(manager.authenticate("  admin  ", "admin123"));
        assertFalse(manager.authenticate("admin", "wrong"));
        assertFalse(manager.authenticate("nobody", "admin123"));
        assertFalse(manager.authenticate(null, "admin123"));
        assertFalse(manager.authenticate("admin", null));
    }

    @Test
    void findsAnExistingAdmin() {
        adminRepo.save(Admin.builder().username("other").password("secret").build());

        assertNotNull(adminRepo.findByUsername("other").orElse(null));
        assertTrue(adminRepo.findByUsername("missing").isEmpty());
    }
}
