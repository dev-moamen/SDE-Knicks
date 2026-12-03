package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class CustomerManagerTest extends AbstractParkifyTest {

    @Test
    void createsTheDemoCustomerWhenTheTableIsEmpty() {
        Customer first = h2db.getCustomerManager().manageCustomers();

        assertEquals("Lajos", first.getName());
        assertEquals(Customer.GenderType.Gay, first.getGender());
        assertEquals(1, customerRepo.count());
    }

    @Test
    void returnsTheExistingCustomerOnLaterCalls() {
        Customer first = h2db.getCustomerManager().manageCustomers();
        Customer second = h2db.getCustomerManager().manageCustomers();

        assertSame(first.getId(), second.getId());
        assertEquals(1, customerRepo.count());
    }
}
