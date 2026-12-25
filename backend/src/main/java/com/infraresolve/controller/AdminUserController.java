package com.infraresolve.controller;

import com.infraresolve.dto.CreateUserRequest;
import com.infraresolve.dto.DepartmentSummaryResponse;
import com.infraresolve.dto.UpdateUserActiveRequest;
import com.infraresolve.dto.UserResponse;
import com.infraresolve.service.AdminUserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> listUsers() {
        return ResponseEntity.ok(adminUserService.listUsers());
    }

    @PostMapping("/users")
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = adminUserService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/users/{id}/active")
    public ResponseEntity<UserResponse> updateUserActive(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserActiveRequest request,
            Authentication authentication) {
        UserResponse updated = adminUserService.updateUserActive(
                id,
                request.getActive(),
                authentication.getName()
        );
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/departments")
    public ResponseEntity<List<DepartmentSummaryResponse>> listDepartments() {
        return ResponseEntity.ok(adminUserService.listActiveDepartments());
    }
}
