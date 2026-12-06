package schoolProject.Knicks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.Models.CustomerAccount;
import schoolProject.Knicks.Models.CustomerAuthManager;
import schoolProject.Knicks.support.AbstractParkifyTest;

class SpringInitTest extends AbstractParkifyTest {

    @Test
    void runSeedsTheDemoDataAndLeavesTheSessionSignedOut() throws Exception {
        springInit.run();

        assertEquals(1, adminRepo.count());
        assertEquals(4, floorRepo.count());
        assertEquals(50, spotRepo.count());
        assertEquals(1, customerRepo.count());
        assertEquals(1, customerAccountRepo.count());
        assertEquals(2, carRepo.count());
        assertEquals(1, paymentRepo.count());
        assertEquals(1, reservationRepo.count());
        assertEquals(1, transactionRepo.count());
        assertNull(h2db.getCurrentUser().getCustomer());

        CustomerAccount account = customerAccountRepo
                .findByEmailIgnoreCase(CustomerAuthManager.DEMO_EMAIL)
                .orElseThrow();
        assertEquals(customerRepo.findAll().get(0).getId(), account.getCustomer().getId());

        Car bmw = carRepo.findById("B-58-BPS").orElseThrow();
        assertEquals("BMW", bmw.getManufacturer());
        assertEquals("M3", bmw.getModel());
        assertEquals("Blue", bmw.getColor());
        assertEquals(2018, bmw.getYear());
        assertEquals(customerRepo.findAll().get(0).getId(), bmw.getCustomer().getId());
        assertNotEquals(CustomerAuthManager.DEMO_PASSWORD, account.getPasswordHash());
        assertTrue(account.getPasswordHash().startsWith("$2"));
    }

    @Test
    void runSkipsTheDemoReservationWhenTheDemoSpotIsMissing() throws Exception {
        springInit.run();
        transactionRepo.deleteAllInBatch();
        reservationRepo.deleteAllInBatch();
        spotRepo.findByCode("G-01").ifPresent(spotRepo::delete);

        springInit.run();

        assertEquals(0, reservationRepo.count());
        assertEquals(0, transactionRepo.count());
        assertEquals(1, customerAccountRepo.count());
    }
}
