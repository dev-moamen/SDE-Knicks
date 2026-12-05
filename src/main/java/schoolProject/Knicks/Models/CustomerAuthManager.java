package schoolProject.Knicks.Models;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Creates and checks the seeded customer accounts. */
@Service
public class CustomerAuthManager {

    public static final String DEMO_EMAIL = "lajos@parkify.local";
    public static final String DEMO_PASSWORD = "parkify123";

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @Autowired
    public CustomerAccountRepo customerAccountRepo;

    public CustomerAccount seedDemoAccount(Customer customer) {
        return customerAccountRepo.findByCustomerId(customer.getId())
                .orElseGet(() -> customerAccountRepo.save(CustomerAccount.builder()
                        .customer(customer)
                        .email(DEMO_EMAIL)
                        .passwordHash(PASSWORD_ENCODER.encode(DEMO_PASSWORD))
                        .build()));
    }

    public Optional<Customer> authenticate(String email, String password) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            return Optional.empty();
        }
        return customerAccountRepo.findByEmailIgnoreCase(email.trim())
                .filter(account -> PASSWORD_ENCODER.matches(password, account.getPasswordHash()))
                .map(CustomerAccount::getCustomer);
    }
}
