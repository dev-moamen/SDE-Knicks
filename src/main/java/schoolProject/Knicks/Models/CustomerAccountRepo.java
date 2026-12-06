package schoolProject.Knicks.Models;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerAccountRepo extends JpaRepository<CustomerAccount, Long> {
    Optional<CustomerAccount> findByEmailIgnoreCase(String email);

    Optional<CustomerAccount> findByCustomerId(long customerId);
}
