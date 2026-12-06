package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class ReservationManagerTest extends AbstractParkifyTest {

    private Customer customer;
    private Car car;
    private ParkingSpot spot;
    private ReservationManager manager;

    @BeforeEach
    void setUp() {
        h2db.getParkingSpotManager().seedParkingLot();
        customer = customerRepo.save(Customer.builder().name("Lajos").build());
        car = carRepo.save(Car.builder()
                .licensePlate("1-ABC-123")
                .manufacturer("Volkswagen")
                .model("Golf")
                .color("Red")
                .year(2019)
                .customer(customer)
                .build());
        spot = spotRepo.findByCode("G-01").orElseThrow();
        manager = h2db.getReservationManager();
    }

    @Test
    void rejectsMissingArguments() {
        LocalDateTime arrival = LocalDateTime.of(2026, 1, 10, 10, 0);
        LocalDateTime departure = arrival.plusHours(2);

        assertThrows(NullPointerException.class,
                () -> manager.createReservation(null, car, spot, arrival, departure));
        assertThrows(NullPointerException.class,
                () -> manager.createReservation(customer, null, spot, arrival, departure));
        assertThrows(NullPointerException.class,
                () -> manager.createReservation(customer, car, null, arrival, departure));
        assertThrows(NullPointerException.class,
                () -> manager.createReservation(customer, car, spot, null, departure));
        assertThrows(NullPointerException.class,
                () -> manager.createReservation(customer, car, spot, arrival, null));
    }

    @Test
    void rejectsClosedSpots() {
        spot.setAvailable(false);
        spotRepo.save(spot);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> manager.createReservation(customer, car, spot,
                        LocalDateTime.of(2026, 1, 10, 10, 0),
                        LocalDateTime.of(2026, 1, 10, 12, 0)));

        assertEquals("That spot is closed for maintenance.", error.getMessage());
    }

    @Test
    void rejectsOverlappingReservationsButAllowsBackToBackBookings() {
        LocalDateTime arrival = LocalDateTime.of(2026, 1, 10, 10, 0);
        manager.createReservation(customer, car, spot, arrival, arrival.plusHours(2));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> manager.createReservation(customer, car, spot,
                        arrival.plusHours(1), arrival.plusHours(3)));
        assertEquals("That spot is already reserved for part of that time.", error.getMessage());

        Reservation later = manager.createReservation(customer, car, spot,
                arrival.plusHours(2), arrival.plusHours(3));
        assertNotNull(later.getId());
    }

    @Test
    void createsAReservationAndRecordsTheTransaction() {
        LocalDateTime arrival = LocalDateTime.of(2026, 1, 10, 10, 0);
        LocalDateTime departure = arrival.plusHours(2);

        Reservation reservation = manager.createReservation(customer, car, spot, arrival, departure);

        assertNotNull(reservation.getId());
        assertEquals(new BigDecimal("6.00"), reservation.getCost());
        assertEquals(1, transactionRepo.count());

        Transaction transaction = transactionRepo.findAll().get(0);
        assertEquals(new BigDecimal("6.00"), transaction.getAmount());
        assertEquals(reservation.getId(), transaction.getReservation().getId());
        assertNotNull(transaction.getPaidAt());
    }

    @Test
    void calculatesHourlyCostsWithARoundedUpMinimumOfOneHour() {
        BigDecimal rate = new BigDecimal("4.00");
        LocalDateTime start = LocalDateTime.of(2026, 1, 10, 10, 0);

        assertEquals(new BigDecimal("4.00"), manager.calculateCost(rate, start, start.plusMinutes(1)));
        assertEquals(new BigDecimal("4.00"), manager.calculateCost(rate, start, start.plusMinutes(59)));
        assertEquals(new BigDecimal("4.00"), manager.calculateCost(rate, start, start.plusHours(1)));
        assertEquals(new BigDecimal("8.00"), manager.calculateCost(rate, start, start.plusHours(1).plusSeconds(1)));
        assertEquals(new BigDecimal("8.00"), manager.calculateCost(rate, start, start.plusHours(2)));
    }

    @Test
    void rejectsMissingRatesAndNonPositiveDurations() {
        LocalDateTime start = LocalDateTime.of(2026, 1, 10, 10, 0);

        assertEquals("Spot rate is missing.", assertThrows(IllegalArgumentException.class,
                () -> manager.calculateCost(null, start, start.plusHours(1))).getMessage());
        assertEquals("Departure must be after arrival.", assertThrows(IllegalArgumentException.class,
                () -> manager.calculateCost(new BigDecimal("4.00"), start, start)).getMessage());
        assertEquals("Departure must be after arrival.", assertThrows(IllegalArgumentException.class,
                () -> manager.calculateCost(new BigDecimal("4.00"), start, start.minusHours(1))).getMessage());
    }

    @Test
    void seedsADemoReservationOnlyWhenTheTableIsEmpty() {
        Reservation seeded = manager.seedDemoReservation(customer, car, spot);

        assertNotNull(seeded);
        assertEquals(1, reservationRepo.count());
        assertEquals(1, transactionRepo.count());

        assertNull(manager.seedDemoReservation(customer, car, spot));
        assertEquals(1, reservationRepo.count());
        assertEquals(1, transactionRepo.count());
    }

    @Test
    void backfillsATransactionForAnOlderDemoReservation() {
        LocalDateTime arrival = LocalDateTime.of(2026, 1, 10, 10, 0);
        reservationRepo.save(Reservation.builder()
                .customer(customer)
                .car(car)
                .spot(spot)
                .arrivalTime(arrival)
                .departureTime(arrival.plusHours(2))
                .cost(new BigDecimal("8.00"))
                .build());

        assertNull(manager.seedDemoReservation(customer, car, spot));
        assertEquals(1, transactionRepo.count());
    }

    @Test
    void findsActiveAndCurrentReservationsForASpot() {
        LocalDateTime now = LocalDateTime.now();
        Reservation active = manager.createReservation(customer, car, spot,
                now.minusHours(1), now.plusHours(1));
        Reservation upcoming = manager.createReservation(customer, car, spot,
                now.plusHours(2), now.plusHours(3));

        assertEquals(1, reservationRepo.findActiveAt(now).size());
        assertEquals(active.getId(), reservationRepo.findActiveAt(now).get(0).getId());
        assertEquals(2, reservationRepo.findCurrentForSpot(spot.getId(), now).size());
        assertEquals(active.getId(), reservationRepo.findCurrentForSpot(spot.getId(), now).get(0).getId());
        assertEquals(upcoming.getId(), reservationRepo.findCurrentForSpot(spot.getId(), now).get(1).getId());
        assertEquals(2, reservationRepo.findByCustomerIdOrderByArrivalTimeDesc(customer.getId()).size());
    }
}
