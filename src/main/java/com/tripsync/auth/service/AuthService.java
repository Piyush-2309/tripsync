
package com.tripsync.auth.service;

import com.tripsync.auth.dto.AuthResponse;
import com.tripsync.auth.dto.LoginRequest;
import com.tripsync.auth.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    // Handles authentication of user credentials.
    private final AuthenticationManager authenticationManager;

    // Generates JWT tokens after successful authentication.
    private final JwtService jwtService;

    // Authenticates the user and generates an access token.
    public AuthResponse login(LoginRequest request) {

        // Step 1: Create an authentication request using email and password.
        // At this stage, this object contains unauthenticated credentials.
        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.email(),
                                request.password()
                        )
                );

        // Step 2: Generate JWT using the authenticated user's email.
        // If authentication fails, execution will not reach this line.
        String token = jwtService.generateToken(authentication.getName());

        // Step 3: Return the JWT details to the client.
        return new AuthResponse(
                token,
                String.valueOf(jwtService.getExpirationSeconds()),
                "Bearer"
        );
    }
}
