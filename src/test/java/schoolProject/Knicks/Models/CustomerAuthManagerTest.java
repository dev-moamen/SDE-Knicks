package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class CustomerAuthManagerTest extends AbstractParkifyTest {

    private Customer customer;
    private CustomerAuthManager manager;

    @BeforeEach
    void setUp() {
        customer = customerRepo.save(Customer.builder().name("Lajos").build());
        manager = h2db.getCustomerAuthManager();
    }

    @Test
    void seedsTheDemoAccountOnlyOnceAndHashesThePassword() {
        CustomerAccount account = manager.seedDemoAccount(customer);

        assertNotNull(account.getId());
        assertEquals(CustomerAuthManager.DEMO_EMAIL, account.getEmail());
        assertNotEquals(CustomerAuthManager.DEMO_PASSWORD, account.getPasswordHash());
        assertTrue(account.getPasswordHash().startsWith("$2"));
        assertEquals(1, customerAccountRepo.count());

        CustomerAccount again = manager.seedDemoAccount(customer);

        assertEquals(account.getId(), again.getId());
        assertEquals(1, customerAccountRepo.count());
    }

    @Test
    void authenticatesTheDemoAccountCaseInsensitivelyAndTrimsTheEmail() {
        manager.seedDemoAccount(customer);

        Customer authenticated = manager.authenticate(
                "  LAJOS@PARKIFY.LOCAL  ", CustomerAuthManager.DEMO_PASSWORD).orElseThrow();

        assertEquals(customer.getId(), authenticated.getId());
    }

    @Test
    void rejectsUnknownEmailsWrongPasswordsAndBlankCredentials() {
        manager.seedDemoAccount(customer);

        assertTrue(manager.authenticate("nobody@parkify.local", CustomerAuthManager.DEMO_PASSWORD).isEmpty());
        assertTrue(manager.authenticate(CustomerAuthManager.DEMO_EMAIL, "wrong").isEmpty());
        assertTrue(manager.authenticate(null, CustomerAuthManager.DEMO_PASSWORD).isEmpty());
        assertTrue(manager.authenticate("", CustomerAuthManager.DEMO_PASSWORD).isEmpty());
        assertTrue(manager.authenticate("   ", CustomerAuthManager.DEMO_PASSWORD).isEmpty());
        assertTrue(manager.authenticate(CustomerAuthManager.DEMO_EMAIL, null).isEmpty());
        assertTrue(manager.authenticate(CustomerAuthManager.DEMO_EMAIL, "").isEmpty());
        assertTrue(manager.authenticate(CustomerAuthManager.DEMO_EMAIL, "   ").isEmpty());
    }
}
