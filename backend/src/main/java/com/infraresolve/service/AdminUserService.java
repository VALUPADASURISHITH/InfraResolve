package com.infraresolve.service;

import com.infraresolve.dto.CreateUserRequest;
import com.infraresolve.dto.DepartmentSummaryResponse;
import com.infraresolve.dto.UserResponse;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.ConflictException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return userRepository.findAllByOrderByIdAsc()
                .stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String trimmedName = request.getName().trim();
        if (trimmedName.isEmpty()) {
            throw new BadRequestException("Name is required");
        }

        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email is already registered");
        }

        Department department = null;
        if (request.getRole() == Role.DEPARTMENT_OFFICIAL) {
            if (request.getDepartmentId() == null) {
                throw new BadRequestException("Department is required for DEPARTMENT_OFFICIAL");
            }
            department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
            if (!department.isActive()) {
                throw new BadRequestException("Selected department is inactive");
            }
        } else if (request.getDepartmentId() != null) {
            throw new BadRequestException("Department assignment is only allowed for DEPARTMENT_OFFICIAL");
        }

        String encodedPassword = passwordEncoder.encode(request.getPassword());
        User user = new User(trimmedName, normalizedEmail, encodedPassword, request.getRole(), department);
        user.setActive(true);

        try {
            User saved = userRepository.saveAndFlush(user);
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email is already registered");
        }
    }

    @Transactional
    public UserResponse updateUserActive(Long userId, boolean active, String currentAdminEmail) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String normalizedAdminEmail = currentAdminEmail.trim().toLowerCase(Locale.ROOT);
        if (!active) {
            if (user.getEmail().equals(normalizedAdminEmail)) {
                throw new BadRequestException("Administrators cannot deactivate their own account");
            }
            if (user.getRole() == Role.ADMIN && user.isActive()) {
                List<User> activeAdmins = userRepository.findActiveByRoleForUpdate(Role.ADMIN);
                if (activeAdmins.size() <= 1) {
                    throw new BadRequestException("Cannot deactivate the last active administrator");
                }
            }
        }

        user.setActive(active);
        User saved = userRepository.saveAndFlush(user);
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<DepartmentSummaryResponse> listActiveDepartments() {
        return departmentRepository.findByActiveTrue()
                .stream()
                .map(dept -> new DepartmentSummaryResponse(dept.getId(), dept.getName()))
                .toList();
    }
}
