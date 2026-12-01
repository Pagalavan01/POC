package com.banking.security;

import com.banking.exception.BankingErrorCodes;
import com.banking.exception.InvalidRequestException;
import com.banking.model.User;
import com.banking.repository.UserRepository;
import com.banking.security.dto.LoginRequest;
import com.banking.security.dto.LoginResponse;
import com.banking.security.dto.LoginResponse.UserInfo;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Handles user login verification (BCrypt) and JWT issuance.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            BCryptPasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Authenticates username and password against stored BCrypt hash and issues a JWT.
     */
    public LoginResponse login(LoginRequest request) {
        if (request == null || isBlank(request.getUsername()) || isBlank(request.getPassword())) {
            throw new InvalidRequestException(
                    BankingErrorCodes.GATEWAY_VALIDATION_FAILED, "Username and password are required.");
        }

        String username = request.getUsername().trim();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BadCredentialsException(BankingErrorCodes.MSG_INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException(BankingErrorCodes.MSG_INVALID_CREDENTIALS);
        }

        String token = jwtService.generateToken(user);
        UserInfo userInfo = new UserInfo(user.getId(), user.getUsername(), user.getRole().name());
        return new LoginResponse(token, "Bearer", userInfo);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
