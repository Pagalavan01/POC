package com.banking;

import static org.assertj.core.api.Assertions.assertThat;

import com.banking.model.Card;
import com.banking.model.Customer;
import com.banking.model.User;
import com.banking.repository.CardRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;
import com.banking.repository.UserRepository;
import com.banking.security.CardEncryptionService;
import com.banking.system2.service.PinHashService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@SpringBootTest
class BankingApplicationTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private PinHashService pinHashService;

    @Autowired
    private CardEncryptionService cardEncryptionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoadsAndSampleDataIsInitialized() throws Exception {
        // Verify all 4 repositories/tables are operational
        assertThat(userRepository.count()).isEqualTo(3);
        assertThat(customerRepository.count()).isEqualTo(2);
        assertThat(cardRepository.count()).isEqualTo(2);
        assertThat(transactionRepository.count()).isZero();

        // Verify Super Admin password uses BCrypt
        User admin = userRepository.findByUsername("admin").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(User.Role.ADMIN);
        assertThat(admin.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("admin123", admin.getPasswordHash())).isTrue();

        // Verify Customer 1 password uses BCrypt and Card 1 PIN uses SHA-256
        User aliceUser = userRepository.findByUsername("alice").orElseThrow();
        assertThat(aliceUser.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("password123", aliceUser.getPasswordHash())).isTrue();

        Customer alice = customerRepository.findByUser(aliceUser).orElseThrow();
        assertThat(alice.getName()).isEqualTo("Alice Johnson");

        Card aliceCard = cardRepository.findByCardNumber("4111111111111234").orElseThrow();
        assertThat(aliceCard.getCardNumber()).startsWith("4");
        assertThat(aliceCard.getMaskedCardNumber()).isEqualTo("**** **** **** 1234");
        assertThat(aliceCard.getBalance()).isEqualByComparingTo(new BigDecimal("1500.00"));

        String expectedAlicePinHash = sha256Hex("1234");
        assertThat(aliceCard.getPinHash()).isEqualTo(expectedAlicePinHash);
        assertThat(aliceCard.getPinHash()).hasSize(64);
        assertThat(aliceCard.getPinHash()).isNotEqualTo("1234");
        assertThat(pinHashService.verifyPin("1234", aliceCard.getPinHash())).isTrue();
        assertThat(pinHashService.verifyPin("0000", aliceCard.getPinHash())).isFalse();

        // Verify Customer 2 password uses BCrypt and Card 2 PIN uses SHA-256
        User bobUser = userRepository.findByUsername("bob").orElseThrow();
        assertThat(bobUser.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("password123", bobUser.getPasswordHash())).isTrue();

        Card bobCard = cardRepository.findByCardNumber("4111111111115678").orElseThrow();
        assertThat(bobCard.getCardNumber()).startsWith("4");
        assertThat(bobCard.getMaskedCardNumber()).isEqualTo("**** **** **** 5678");
        assertThat(bobCard.getBalance()).isEqualByComparingTo(new BigDecimal("500.00"));

        String expectedBobPinHash = sha256Hex("9876");
        assertThat(bobCard.getPinHash()).isEqualTo(expectedBobPinHash);
        assertThat(bobCard.getPinHash()).hasSize(64);
        assertThat(bobCard.getPinHash()).isNotEqualTo("9876");
        assertThat(pinHashService.verifyPin("9876", bobCard.getPinHash())).isTrue();
        assertThat(pinHashService.verifyPin("1234", bobCard.getPinHash())).isFalse();

        // Verify card numbers are stored AES-256-GCM encrypted (not plaintext) in the database
        String storedAliceCipher = jdbcTemplate.queryForObject(
                "SELECT card_number FROM cards WHERE id = ?", String.class, aliceCard.getId());
        assertThat(storedAliceCipher).isNotEqualTo("4111111111111234");
        assertThat(storedAliceCipher).doesNotContain("4111");
        assertThat(cardEncryptionService.decrypt(storedAliceCipher)).isEqualTo("4111111111111234");

        // Verify random IV produces distinct ciphertexts for identical input
        String encrypted1 = cardEncryptionService.encrypt("4111111111111234");
        String encrypted2 = cardEncryptionService.encrypt("4111111111111234");
        assertThat(encrypted1).isNotEqualTo(encrypted2);
        assertThat(cardEncryptionService.decrypt(encrypted1)).isEqualTo("4111111111111234");
        assertThat(cardEncryptionService.decrypt(encrypted2)).isEqualTo("4111111111111234");
    }

    private String sha256Hex(String input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
    }
}
