package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class CarManagerTest extends AbstractParkifyTest {

    @Test
    void createsTheDemoCarAndAttachesTheOwner() {
        Customer customer = savedCustomer("Lajos");

        Car car = h2db.getCarManager().managerCars(customer);

        assertEquals("1-ABC-123", car.getLicensePlate());
        assertEquals("Volkswagen", car.getManufacturer());
        assertEquals("Golf", car.getModel());
        assertEquals("Red", car.getColor());
        assertEquals(2019, car.getYear());
        assertEquals(customer.getId(), car.getCustomer().getId());
    }

    @Test
    void seedsTheDemoBmwAlongsideTheDemoCar() {
        Customer customer = savedCustomer("Lajos");

        h2db.getCarManager().managerCars(customer);

        Car bmw = carRepo.findById("B-58-BPS").orElseThrow();
        assertEquals("BMW", bmw.getManufacturer());
        assertEquals("M3", bmw.getModel());
        assertEquals("Blue", bmw.getColor());
        assertEquals(2018, bmw.getYear());
        assertEquals(customer.getId(), bmw.getCustomer().getId());
        assertEquals(2, carRepo.count());
    }

    @Test
    void reusesAnExistingCarOnLaterCalls() {
        Customer customer = savedCustomer("Lajos");
        Car first = h2db.getCarManager().managerCars(customer);
        Car second = h2db.getCarManager().managerCars(customer);

        assertEquals(first.getLicensePlate(), second.getLicensePlate());
        assertEquals(2, carRepo.count());
    }

    @Test
    void savesACarForACustomerAndFindsItByCustomerId() {
        Customer customer = savedCustomer("Lajos");
        Car car = Car.builder()
                .licensePlate("X-123-YZ")
                .manufacturer("Volvo")
                .model("V40")
                .color("Blue")
                .year(2020)
                .customer(customer)
                .build();

        h2db.getCarManager().saveCar(car);

        List<Car> cars = carRepo.findByCustomerId(customer.getId());
        assertEquals(1, cars.size());
        assertEquals("X-123-YZ", cars.get(0).getLicensePlate());
        assertNotNull(cars.get(0).getCustomer());
    }

    private Customer savedCustomer(String name) {
        return customerRepo.save(Customer.builder().name(name).build());
    }
}
