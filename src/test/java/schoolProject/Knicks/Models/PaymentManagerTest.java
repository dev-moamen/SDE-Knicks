package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class PaymentManagerTest extends AbstractParkifyTest {

    @Test
    void createsTheDemoCardAndAttachesTheOwner() {
        Customer customer = savedCustomer("Lajos");

        Payment payment = h2db.getPaymentManager().managerPayments(customer);

        assertEquals(1234512345123451L, payment.getNumber());
        assertEquals("Lajos", payment.getName());
        assertEquals(8, payment.getMonth());
        assertEquals(2029, payment.getYear());
        assertSame(customer.getId(), payment.getCustomer().getId());
    }

    @Test
    void reusesAnExistingCardOnLaterCalls() {
        Customer customer = savedCustomer("Lajos");
        Payment first = h2db.getPaymentManager().managerPayments(customer);
        Payment second = h2db.getPaymentManager().managerPayments(customer);

        assertEquals(first.getId(), second.getId());
        assertEquals(1, paymentRepo.count());
    }

    @Test
    void savesACardAndFindsItByCustomerId() {
        Customer customer = savedCustomer("Lajos");
        Payment payment = Payment.builder()
                .number(4000123412341234L)
                .name("Lajos")
                .month(12)
                .year(2030)
                .cvv(123)
                .customer(customer)
                .build();

        h2db.getPaymentManager().savePayment(payment);

        List<Payment> payments = paymentRepo.findByCustomerId(customer.getId());
        assertEquals(1, payments.size());
        assertEquals(4000123412341234L, payments.get(0).getNumber());
    }

    private Customer savedCustomer(String name) {
        return customerRepo.save(Customer.builder().name(name).build());
    }
}
