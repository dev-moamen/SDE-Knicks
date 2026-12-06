package schoolProject.Knicks;

import org.springframework.stereotype.Service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import schoolProject.Knicks.Models.*;

@Service
@Getter
@RequiredArgsConstructor // Autowires final objects
public class H2DB {
    private final CustomerManager customerManager;
    private final CustomerAuthManager customerAuthManager;
    private final CarManager carManager;
    private final PaymentManager paymentManager;
    private final ReservationManager reservationManager;
    private final ParkingSpotManager parkingSpotManager;
    private final AdminManager adminManager;
    private final CurrentUser currentUser;
}
