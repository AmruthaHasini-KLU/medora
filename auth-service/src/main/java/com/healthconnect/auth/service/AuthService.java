
package com.healthconnect.auth.service;

import com.healthconnect.auth.dto.AuthProfileUpdateRequest;
import com.healthconnect.auth.dto.RegistrationRequest;
import com.healthconnect.auth.dto.UserResponse;
import com.healthconnect.auth.entity.User;
import com.healthconnect.auth.repository.UserRepository;
import com.healthconnect.auth.security.JwtUtil;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private static final Set<String> SELF_REGISTERED_ROLES =
            Set.of("PATIENT", "DOCTOR");

    private static final Set<String> ALL_ROLES =
            Set.of("PATIENT", "DOCTOR", "PHARMACIST", "LAB_STAFF", "ADMIN");

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UserRepository userRepository,
            JwtUtil jwtUtil,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
    }
@Transactional
public void createInitialAdmin() {

    String username = "admin@medora.local";

    if (userRepository.existsByUsername(username)) {
        return;
    }

    User admin = new User();
    admin.setUsername(username);
    admin.setPassword(passwordEncoder.encode("MedoraAdmin@2026"));
    admin.setRole("ADMIN");
    admin.setName("Medora Administrator");

    userRepository.save(admin);
}
    // ==========================================
    // REGISTER
    // ==========================================

    @Transactional
    public UserResponse register(RegistrationRequest request) {

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Registration details are required.");
        }

        String username = normalizeUsername(request.username());

        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists.");
        }

        String role = request.role() == null || request.role().isBlank()
                ? "PATIENT"
                : request.role().trim().toUpperCase(Locale.ROOT);

        if (!SELF_REGISTERED_ROLES.contains(role)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only patient and doctor accounts can be self-registered.");
        }

        validatePasswordLength(request.password());

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setName(normalizeOptional(request.name()));
        user.setPhone(normalizeOptional(request.phone()));

        User savedUser = userRepository.save(user);

        return toResponse(savedUser);
    }

    // ==========================================
    // LOGIN - GENERATE JWT DIRECTLY
    // ==========================================

    @Transactional
    public VerificationResult login(String rawUsername, String password) {

        String username = normalizeUsername(rawUsername);

        User user = userRepository.findByUsername(username);

        if (user == null || !matchesAndUpgradeLegacyPassword(user, password)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Email or password is incorrect.");
        }

        String role = normalizeRole(user.getRole());

        String token = jwtUtil.generateToken(username, role);

        return new VerificationResult(
                "AUTHENTICATED",
                toResponse(user, role),
                token
        );
    }

    // ==========================================
    // CURRENT LOGGED-IN USER
    // ==========================================

    @Transactional(readOnly = true)
    public UserResponse currentUser(String username) {

        User user = userRepository.findByUsername(
                normalizeUsername(username));

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Account is unavailable.");
        }

        return toResponse(user);
    }

    // ==========================================
    // UPDATE PROFILE
    // ==========================================

    @Transactional
    public UserResponse updateCurrentUser(
            String username,
            AuthProfileUpdateRequest request) {

        User user = userRepository.findByUsername(
                normalizeUsername(username));

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Account is unavailable.");
        }

        if (request.name() == null || request.name().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Name cannot be empty.");
        }

        user.setName(request.name().trim());
        user.setPhone(normalizeOptional(request.phone()));

        return toResponse(userRepository.save(user));
    }

    // ==========================================
    // ADMIN - CREATE MANAGED USER
    // ==========================================

    @Transactional
    public UserResponse createManagedUser(RegistrationRequest request) {

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User details are required.");
        }

        String username = normalizeUsername(request.username());

        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists.");
        }

        String role = request.role() == null
                ? ""
                : request.role().trim().toUpperCase(Locale.ROOT);

        if (!ALL_ROLES.contains(role)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The requested role is not supported.");
        }

        validatePasswordLength(request.password());

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setName(normalizeOptional(request.name()));
        user.setPhone(normalizeOptional(request.phone()));

        return toResponse(userRepository.save(user));
    }

    // ==========================================
    // PASSWORD VALIDATION
    // ==========================================

    private void validatePasswordLength(String password) {

        if (password == null || password.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password is required.");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes.");
        }

        if (password.length() < 8) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain at least 8 characters.");
        }
    }

    // ==========================================
    // LEGACY PASSWORD SUPPORT
    // ==========================================

    private boolean matchesAndUpgradeLegacyPassword(
            User user,
            String rawPassword) {

        if (user.getPassword() == null || rawPassword == null) {
            return false;
        }

        String storedPassword = user.getPassword();

        if (storedPassword.startsWith("$2a$")
                || storedPassword.startsWith("$2b$")
                || storedPassword.startsWith("$2y$")) {

            return passwordEncoder.matches(
                    rawPassword, storedPassword);
        }

        // Upgrade old plain-text passwords after successful login.
        boolean matches = MessageDigest.isEqual(
                storedPassword.getBytes(StandardCharsets.UTF_8),
                rawPassword.getBytes(StandardCharsets.UTF_8));

        if (matches) {
            user.setPassword(passwordEncoder.encode(rawPassword));
            userRepository.save(user);
        }

        return matches;
    }

    // ==========================================
    // USERNAME NORMALIZATION
    // ==========================================

    private static String normalizeUsername(String username) {

        if (username == null || username.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email is required.");
        }

        return username.trim().toLowerCase(Locale.ROOT);
    }

    // ==========================================
    // OPTIONAL FIELD NORMALIZATION
    // ==========================================

    private static String normalizeOptional(String value) {

        return value == null || value.isBlank()
                ? null
                : value.trim();
    }

    // ==========================================
    // ROLE VALIDATION
    // ==========================================

    private static String normalizeRole(String role) {

        String normalized = role == null || role.isBlank()
                ? "PATIENT"
                : role.trim().toUpperCase(Locale.ROOT);

        if (!ALL_ROLES.contains(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account role is not supported.");
        }

        return normalized;
    }

    // ==========================================
    // USER RESPONSE
    // ==========================================

    private UserResponse toResponse(User user) {

        return toResponse(user, normalizeRole(user.getRole()));
    }

    private UserResponse toResponse(User user, String role) {

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getName(),
                user.getPhone(),
                role
        );
    }

    // ==========================================
    // LOGIN RESPONSE
    // ==========================================

    public record VerificationResult(
            String status,
            UserResponse user,
            String accessToken) {
    }
}
