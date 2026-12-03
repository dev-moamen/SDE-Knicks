package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class AdminManagerTest extends AbstractParkifyTest {

    @Test
    void seedsTheDefaultAdminOnlyOnce() {
        AdminManager manager = h2db.getAdminManager();

        manager.seedDefaultAdmin();
        manager.seedDefaultAdmin();

        assertEquals(1, adminRepo.count());
        Admin admin = adminRepo.findByUsername(AdminManager.DEFAULT_USERNAME).orElseThrow();
        assertEquals(AdminManager.DEFAULT_PASSWORD, admin.getPassword());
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
