package schoolProject.Knicks.Models;

import java.util.Objects;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Creates and checks customer accounts. */
@Service
public class CustomerAuthManager {

    public static final String DEMO_EMAIL = "lajos@parkify.local";
    public static final String DEMO_PASSWORD = "parkify123";
    public static final int MIN_PASSWORD_LENGTH = 8;

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @Autowired
    public CustomerAccountRepo customerAccountRepo;

    @Autowired
    public CustomerRepo customerRepo;

    public CustomerAccount seedDemoAccount(Customer customer) {
        return customerAccountRepo.findByCustomerId(customer.getId())
                .orElseGet(() -> customerAccountRepo.save(CustomerAccount.builder()
                        .customer(customer)
                        .email(DEMO_EMAIL)
                        .passwordHash(PASSWORD_ENCODER.encode(DEMO_PASSWORD))
                        .build()));
    }

    /** Creates a customer profile and its login account, or returns empty for invalid or duplicate data. */
    @Transactional
    public Optional<Customer> register(String name, String email, String password) {
        String customerName = Objects.toString(name, "").trim();
        String customerEmail = Objects.toString(email, "").trim();
        String rawPassword = Objects.toString(password, "");

        if (!StringUtils.hasText(customerName)
                || !isValidEmail(customerEmail)
                || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            return Optional.empty();
        }
        if (customerAccountRepo.findByEmailIgnoreCase(customerEmail).isPresent()) {
            return Optional.empty();
        }

        Customer customer = customerRepo.save(Customer.builder()
                .name(customerName)
                .email(customerEmail)
                .build());
        customerAccountRepo.save(CustomerAccount.builder()
                .customer(customer)
                .email(customerEmail)
                .passwordHash(PASSWORD_ENCODER.encode(rawPassword))
                .build());
        return Optional.of(customer);
    }

    public Optional<Customer> authenticate(String email, String password) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            return Optional.empty();
        }
        return customerAccountRepo.findByEmailIgnoreCase(email.trim())
                .filter(account -> PASSWORD_ENCODER.matches(password, account.getPasswordHash()))
                .map(CustomerAccount::getCustomer);
    }

    /** Small, dependency-free check that is good enough for the demo sign-up form. */
    public static boolean isValidEmail(String email) {
        return email != null && email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }
}
