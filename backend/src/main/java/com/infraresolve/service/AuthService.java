package com.infraresolve.service;

import com.infraresolve.dto.RegisterRequest;
import com.infraresolve.dto.UserResponse;
import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.ConflictException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.repository.UserRepository;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String trimmedName = request.getName().trim();
        if (trimmedName.isEmpty()) {
            throw new BadRequestException("Name is required");
        }

        if (request.getRole() != Role.STUDENT && request.getRole() != Role.STAFF) {
            throw new BadRequestException("Public registration is only allowed for STUDENT and STAFF roles");
        }

        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email is already registered");
        }

        String encodedPassword = passwordEncoder.encode(request.getPassword());
        User user = new User(trimmedName, normalizedEmail, encodedPassword, request.getRole(), null);
        user.setActive(true);

        try {
            User saved = userRepository.saveAndFlush(user);
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email is already registered");
        }
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }
}
