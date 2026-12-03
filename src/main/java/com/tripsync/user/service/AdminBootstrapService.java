package com.tripsync.user.service;

import com.tripsync.user.enums.AccountStatus;
import com.tripsync.user.enums.Role;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminBootstrapService {

    // Used to check and save users in the database.
    private final UserRepository userRepository;

    // Used to hash the admin password before storing it.
    private final PasswordEncoder passwordEncoder;

    // Ensures the database operations execute within one transaction.
    @Transactional
    public void createInitialAdmin(
            String email, String password, String fullName) {

        // Validate that the admin email is provided.
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Admin email is required.");
        }

        // Validate that the admin password is provided.
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Admin password is required.");
        }

        // Validate that the admin's full name is provided.
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalStateException("Admin fullName is required.");
        }

        // Normalize email to avoid case and whitespace differences.
        String normalizedEmail = email.trim().toLowerCase();

        // Check whether an account with this email already exists.
        var existingUser = userRepository.findByEmail(normalizedEmail);

        if (existingUser.isPresent()) {

            // If the email belongs to a normal user, do not promote
            // that account to ADMIN automatically.
            if (existingUser.get().getRole() != Role.ADMIN) {
                throw new IllegalStateException(
                        "Email already belongs to a non-admin account." +
                                "No role changes were made."
                );
            }

            // An ADMIN with this email already exists.
            // Do not create another account or overwrite its password.
            return;
        }

        // Create a new User entity for the initial administrator.
        User admin = new User();

        admin.setFullName(fullName);
        admin.setEmail(normalizedEmail);

        // Hash the password; never save the raw password.
        admin.setPasswordHash(passwordEncoder.encode(password));

        // Assign ADMIN privileges.
        admin.setRole(Role.ADMIN);

        // Make the account active so it can log in.
        admin.setStatus(AccountStatus.ACTIVE);

        // Persist the initial administrator in the database.
        userRepository.save(admin);
    }
}
