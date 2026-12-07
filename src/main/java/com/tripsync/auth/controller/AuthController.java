
package com.tripsync.auth.controller;

import com.tripsync.auth.dto.AuthResponse;
import com.tripsync.auth.dto.LoginRequest;
import com.tripsync.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    // Service responsible for login authentication.
    private final AuthService authService;

    // POST /auth/login
    @Operation(summary = "login", description = "Authenticate User ang Generate JWT")
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<?> login(
            // Validate incoming email and password fields.
            @Valid @RequestBody LoginRequest request) {

        try {
            // Authenticate credentials and generate JWT.
            AuthResponse response = authService.login(request);

            // Return token details with HTTP 200 OK.
            return ResponseEntity.ok(response);

        } catch (AuthenticationException ex) {

            // Return HTTP 401 when authentication fails.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid email or password, or account is disabled");
        }
    }
}
