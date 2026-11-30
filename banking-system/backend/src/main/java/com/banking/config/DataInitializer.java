package com.banking.config;

import com.banking.model.Card;
import com.banking.model.Customer;
import com.banking.model.User;
import com.banking.repository.CardRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.UserRepository;
import com.banking.system2.service.PinHashService;
import java.math.BigDecimal;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Populates the H2 in-memory database with sample users, customers, and cards on startup.
 * User login passwords use BCrypt, while card PINs use SHA-256.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final CardRepository cardRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final PinHashService pinHashService;

    public DataInitializer(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            CardRepository cardRepository,
            BCryptPasswordEncoder passwordEncoder,
            PinHashService pinHashService) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.cardRepository = cardRepository;
        this.passwordEncoder = passwordEncoder;
        this.pinHashService = pinHashService;
    }

    @Override
    public void run(String... args) {
        // Avoid duplicate inserts if data is already present
        if (userRepository.count() > 0) {
            return;
        }

        // 1. Create Super Admin user (BCrypt password hash)
        User admin = new User(
                "admin",
                passwordEncoder.encode("admin123"),
                User.Role.ADMIN
        );
        userRepository.save(admin);

        // 2. Create first Customer user, profile, and card (PIN: 1234 -> SHA-256)
        User aliceUser = new User(
                "alice",
                passwordEncoder.encode("password123"),
                User.Role.CUSTOMER
        );
        userRepository.save(aliceUser);

        Customer alice = new Customer(
                "Alice Johnson",
                "alice@example.com",
                "+1-555-0101",
                aliceUser
        );
        customerRepository.save(alice);

        Card aliceCard = new Card(
                "4111111111111234",
                pinHashService.hashPin("1234"),
                new BigDecimal("1500.00"),
                alice
        );
        cardRepository.save(aliceCard);

        // 3. Create second Customer user, profile, and card (PIN: 9876 -> SHA-256)
        User bobUser = new User(
                "bob",
                passwordEncoder.encode("password123"),
                User.Role.CUSTOMER
        );
        userRepository.save(bobUser);

        Customer bob = new Customer(
                "Bob Smith",
                "bob@example.com",
                "+1-555-0102",
                bobUser
        );
        customerRepository.save(bob);

        Card bobCard = new Card(
                "4111111111115678",
                pinHashService.hashPin("9876"),
                new BigDecimal("500.00"),
                bob
        );
        cardRepository.save(bobCard);
    }
}
