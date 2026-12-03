
package com.tripsync.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    // Secret key used to sign and verify JWT tokens.
    private final SecretKey signingKey;

    // Token validity duration in milliseconds.
    private final Long expirationMs;

    // Constructor injection of JWT configuration properties.
    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") Long expirationMs) {

        // Decode the Base64 secret into bytes.
        byte[] keyBytes = Decoders.BASE64.decode(secret);

        // Generate an HMAC secret key from the decoded bytes.
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        this.expirationMs = expirationMs;
    }

    // Generates a signed JWT token for the given user's email.
    public String generateToken(String email) {

        // Capture the current time.
        Date now = new Date();

        // Calculate when the token should expire.
        Date expiry = new Date(now.getTime() + expirationMs);

        // Build, sign and return the compact JWT string.
        return Jwts.builder()
                .subject(email)          // Store email as the token subject.
                .issuedAt(now)            // Token creation time.
                .expiration(expiry)       // Token expiration time.
                .signWith(signingKey)     // Digitally sign the token.
                .compact();               // Generate the final JWT string.
    }

    // Extracts the username (email) from the JWT.
    public String extractUsername(String token) {
        return extractClaims(token).getSubject();
    }

    // Checks whether the token belongs to the given email
    // and has not expired.
    public boolean isTokenValid(String token, String email) {

        Claims claims = extractClaims(token);

        return email.equals(claims.getSubject())
                && claims.getExpiration().after(new Date());
    }

    // Parses the JWT and verifies its signature.
    private Claims extractClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)  // Verify using our secret key.
                .build()
                .parseSignedClaims(token) // Parse and verify signed JWT.
                .getPayload();            // Return the token's claims.
    }

    // Returns the token expiration duration in seconds.
    public Long getExpirationSeconds() {
        return expirationMs / 1000;
    }
}
