package schoolProject.Knicks.support;

import java.lang.reflect.Field;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;

import schoolProject.Knicks.H2DB;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.SpringInit;
import schoolProject.Knicks.Models.AdminRepo;
import schoolProject.Knicks.Models.CarRepo;
import schoolProject.Knicks.Models.CustomerAccountRepo;
import schoolProject.Knicks.Models.CustomerRepo;
import schoolProject.Knicks.Models.ParkingFloorRepo;
import schoolProject.Knicks.Models.ParkingSpotRepo;
import schoolProject.Knicks.Models.PaymentRepo;
import schoolProject.Knicks.Models.ReservationRepo;
import schoolProject.Knicks.Models.TransactionRepo;

/** Boots the application on an in-memory database and gives each test a clean, deterministic lot. */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AbstractParkifyTest {

    @Autowired protected ConfigurableApplicationContext applicationContext;
    @Autowired protected SpringInit springInit;
    @Autowired protected H2DB h2db;

    @Autowired protected AdminRepo adminRepo;
    @Autowired protected CustomerRepo customerRepo;
    @Autowired protected CustomerAccountRepo customerAccountRepo;
    @Autowired protected CarRepo carRepo;
    @Autowired protected PaymentRepo paymentRepo;
    @Autowired protected ParkingFloorRepo floorRepo;
    @Autowired protected ParkingSpotRepo spotRepo;
    @Autowired protected ReservationRepo reservationRepo;
    @Autowired protected TransactionRepo transactionRepo;

    @BeforeAll
    void installJavaFxContext() throws Exception {
        JavaFxTestSupport.ensureStarted();
        Field field = JavaFX.class.getDeclaredField("springContext");
        field.setAccessible(true);
        field.set(null, applicationContext);
    }

    @BeforeEach
    void clearDatabase() {
        transactionRepo.deleteAllInBatch();
        reservationRepo.deleteAllInBatch();
        carRepo.deleteAllInBatch();
        paymentRepo.deleteAllInBatch();
        customerAccountRepo.deleteAllInBatch();
        customerRepo.deleteAllInBatch();
        spotRepo.deleteAllInBatch();
        floorRepo.deleteAllInBatch();
        adminRepo.deleteAllInBatch();
        h2db.getCurrentUser().setCustomer(null);
        JavaFxTestSupport.setSpringContext(applicationContext);
    }

    /** Seeds the same demo data the desktop app creates on first launch and signs the demo customer in. */
    protected void seedApplicationData() throws Exception {
        springInit.run();
        h2db.getCurrentUser().setCustomer(customerRepo.findAll().stream().findFirst().orElseThrow());
    }
}
