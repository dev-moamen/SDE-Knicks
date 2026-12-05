package schoolProject.Knicks.Models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Login credentials for a customer, kept separate from the profile record. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
public class CustomerAccount {

    @Id
    @GeneratedValue
    long id;

    @Column(nullable = false, unique = true)
    String email;

    @ToString.Exclude
    @Column(nullable = false)
    String passwordHash;

    @OneToOne(optional = false)
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    Customer customer;
}
