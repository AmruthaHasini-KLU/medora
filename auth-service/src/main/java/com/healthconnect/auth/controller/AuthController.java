
package com.healthconnect.auth.controller;

import com.healthconnect.auth.dto.AuthProfileUpdateRequest;
import com.healthconnect.auth.dto.LoginRequest;
import com.healthconnect.auth.dto.RegistrationRequest;
import com.healthconnect.auth.dto.UserResponse;
import com.healthconnect.auth.service.AuthService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    // ==========================================
    // REGISTER
    // POST /auth/register
    // ==========================================

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegistrationRequest request) {

        UserResponse user = service.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(user);
    }

    // ==========================================
    // LOGIN
    // POST /auth/login
    // ==========================================

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {

        AuthService.VerificationResult result =
                service.login(request.username(), request.password());

        LoginResponse response = new LoginResponse(
                result.status(),
                result.user(),
                result.accessToken()
        );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // CURRENT LOGGED-IN USER
    // GET /auth/me
    // ==========================================

    @GetMapping("/me")
    public UserResponse currentUser(Authentication authentication) {

        return service.currentUser(authentication.getName());
    }

    // ==========================================
    // UPDATE PROFILE
    // PUT /auth/me
    // ==========================================

    @PutMapping("/me")
    public UserResponse updateCurrentUser(
            Authentication authentication,
            @Valid @RequestBody AuthProfileUpdateRequest request) {

        return service.updateCurrentUser(
                authentication.getName(),
                request
        );
    }

    // ==========================================
    // LOGOUT
    // POST /auth/logout
    // ==========================================

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {

        // JWT is stateless. The client must discard its token.
        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // ADMIN - CREATE USER
    // POST /auth/admin/users
    // ==========================================

    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse createManagedUser(
            @Valid @RequestBody RegistrationRequest request) {

        return service.createManagedUser(request);
    }

    // ==========================================
    // LOGIN RESPONSE
    // ==========================================

    public record LoginResponse(
            String status,
            UserResponse user,
            String accessToken
    ) {
    }
}
