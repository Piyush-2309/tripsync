package com.tripsync.auth.security;

import com.tripsync.auth.service.CustomUserDetailsService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    // Executes once per request within this filter's lifecycle.
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        // Step 1: Read the Authorization header.
        String authorizationHeader = request.getHeader("Authorization");

        // Step 2: Continue normally if the header is missing
        // or does not contain a Bearer token.
        if (authorizationHeader == null ||
                !authorizationHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        // Step 3: Remove "Bearer " and extract the actual JWT.
        String token = authorizationHeader.substring(7);

        try {
            // Step 4: Extract the user's email from the JWT subject.
            String email = jwtService.extractUsername(token);

            // Avoid authenticating again if authentication
            // already exists in the SecurityContext.
            if (email != null &&
                    SecurityContextHolder.getContext().getAuthentication() == null) {

                // Step 5: Load the user's details from the database.
                UserDetails userDetails =
                        userDetailsService.loadUserByUsername(email);

                // Step 6: Validate the JWT and check account status.
                if (jwtService.isTokenValid(token, userDetails.getUsername())
                        && userDetails.isEnabled()) {

                    // Step 7: Create an authenticated security token
                    // containing the user's details and authorities.
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );

                    // Attach request-related details to authentication.
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource()
                                    .buildDetails(request));

                    // Step 8: Store authentication in Spring Security context.
                    SecurityContextHolder.getContext()
                            .setAuthentication(authentication);
                }
            }

        } catch (JwtException | IllegalArgumentException ex) {

            // Clear the context if the JWT is invalid or malformed.
            SecurityContextHolder.clearContext();
        }

        // Step 9: Continue to the next filter or application endpoint.
        filterChain.doFilter(request, response);
    }
}
