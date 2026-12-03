
package com.tripsync.user.service;

import com.tripsync.user.dto.ChangePasswordRequest;
import com.tripsync.user.dto.RegisterRequest;
import com.tripsync.user.dto.UpdateUserRequest;
import com.tripsync.user.dto.UserResponse;
import com.tripsync.user.enums.AccountStatus;
import com.tripsync.user.enums.Role;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    // Dependencies injected through constructor by Lombok.
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // Registers a new user.
    public UserResponse register(RegisterRequest request) {

        // Normalize email by removing leading and trailing spaces.
        String email = request.email().trim();

        // Prevent registration with an already registered email.
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email is already registered");
        }

        // Create and populate the User entity.
        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);

        // Never store plain-text passwords.
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        // Assign default role and account status.
        user.setRole(Role.USER);
        user.setStatus(AccountStatus.ACTIVE);

        // Persist the user in the database.
        User savedUser = userRepository.save(user);

        // Return only the required user information through a DTO.
        return new UserResponse(
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedUser.getStatus()
        );
    }

    // Retrieves all users and converts their entities into DTOs.
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole(),
                        user.getStatus()
                ))
                .toList();
    }

    // Retrieves a specific user using their ID.
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {

        // Find the user or throw 404 if they do not exist.
        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "User not found"
                        ));

        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus()
        );
    }

    // Changes the password of the currently authenticated user.
    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {

        // Identify the user using their authenticated email.
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "User not found"));

        // Only active accounts can change their passwords.
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Account is not active");
        }

        // Verify the current password against the stored BCrypt hash.
        if (!passwordEncoder.matches(
                request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }

        // Prevent the user from reusing their existing password.
        if (passwordEncoder.matches(
                request.newPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different from current password");
        }

        // Hash and save the new password.
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    // Resets a user's password using their ID.
    @Transactional
    public void resetPassword(Long id, String newPassword) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "User not found"));

        // Prevent this operation from resetting an ADMIN's password.
        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Admin password cannot be reset through this endpoint");
        }

        // Do not allow the existing password to be reused.
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different from current password");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    // Updates a user's profile information.
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "User not found"));

        String email = request.email().trim();

        // Check whether another user is already using this email.
        // Ignore the current user if the email has not changed.
        userRepository.findByEmail(email)
                .filter(existingUser ->
                        !existingUser.getId().equals(user.getId()))
                .ifPresent(existingUser -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "Email is already registered");
                });

        user.setFullName(request.fullName().trim());
        user.setEmail(email);

        User savedUser = userRepository.save(user);

        return toUserResponse(savedUser);
    }

    // Changes a user's account status, for example ACTIVE or INACTIVE.
    @Transactional
    public UserResponse updateUserStatus(Long id, AccountStatus status) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "User not found"));

        // Protect ADMIN accounts from status changes through this method.
        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Admin account status cannot be changed here");
        }

        user.setStatus(status);

        User savedUser = userRepository.save(user);
        return toUserResponse(savedUser);
    }

    // Deletes a user account.
    @Transactional
    public void deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "User not found"));

        // Prevent deletion of ADMIN accounts.
        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Admin accounts cannot be deleted through this endpoint");
        }

        userRepository.delete(user);
    }

    // Reusable method to convert a User entity into a UserResponse DTO.
    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus()
        );
    }
}
