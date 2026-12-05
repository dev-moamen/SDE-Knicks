package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void registersANewCustomerWithATrimmedProfileAndHashedPassword() {
        Customer registered = manager.register(
                "  Jane Doe  ", "  Jane@Example.com  ", "longenough").orElseThrow();

        assertEquals("Jane Doe", registered.getName());
        assertEquals("Jane@Example.com", registered.getEmail());
        assertEquals(2, customerRepo.count());
        assertEquals(1, customerAccountRepo.count());

        CustomerAccount account = customerAccountRepo
                .findByEmailIgnoreCase("jane@example.com")
                .orElseThrow();
        assertEquals(registered.getId(), account.getCustomer().getId());
        assertNotEquals("longenough", account.getPasswordHash());
        assertTrue(account.getPasswordHash().startsWith("$2"));
        assertTrue(manager.authenticate("JANE@EXAMPLE.COM", "longenough").isPresent());
    }

    @Test
    void rejectsInvalidRegistrationDataWithoutCreatingRows() {
        assertTrue(manager.register(" ", "jane@example.com", "longenough").isEmpty());
        assertTrue(manager.register(null, "jane@example.com", "longenough").isEmpty());
        assertTrue(manager.register("Jane", null, "longenough").isEmpty());
        assertTrue(manager.register("Jane", "not-an-email", "longenough").isEmpty());
        assertTrue(manager.register("Jane", "jane@example.com", null).isEmpty());
        assertTrue(manager.register("Jane", "jane@example.com", "short").isEmpty());
        assertFalse(CustomerAuthManager.isValidEmail(null));
        assertFalse(CustomerAuthManager.isValidEmail(""));

        assertEquals(1, customerRepo.count());
        assertEquals(0, customerAccountRepo.count());
    }

    @Test
    void rejectsDuplicateEmailsCaseInsensitively() {
        assertTrue(manager.register("Jane", "jane@example.com", "longenough").isPresent());

        assertTrue(manager.register("Other Jane", "JANE@EXAMPLE.COM", "another-pass").isEmpty());

        assertEquals(2, customerRepo.count());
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
