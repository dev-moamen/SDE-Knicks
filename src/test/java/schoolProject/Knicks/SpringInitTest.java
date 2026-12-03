package schoolProject.Knicks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class SpringInitTest extends AbstractParkifyTest {

    @Test
    void runSeedsTheDemoDataAndCurrentUser() throws Exception {
        springInit.run();

        assertEquals(1, adminRepo.count());
        assertEquals(4, floorRepo.count());
        assertEquals(50, spotRepo.count());
        assertEquals(1, customerRepo.count());
        assertEquals(1, carRepo.count());
        assertEquals(1, paymentRepo.count());
        assertEquals(1, reservationRepo.count());
        assertEquals(1, transactionRepo.count());
        assertNotNull(h2db.getCurrentUser().getCustomer());
        assertEquals("Lajos", h2db.getCurrentUser().getCustomer().getName());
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
    }
}
