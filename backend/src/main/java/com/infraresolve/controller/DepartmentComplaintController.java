package com.infraresolve.controller;

import com.infraresolve.dto.ComplaintResponse;
import com.infraresolve.dto.ResolveComplaintRequest;
import com.infraresolve.dto.UpdateExpectedResolutionRequest;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.service.DepartmentComplaintService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/department/complaints")
public class DepartmentComplaintController {

    private final DepartmentComplaintService departmentComplaintService;

    public DepartmentComplaintController(DepartmentComplaintService departmentComplaintService) {
        this.departmentComplaintService = departmentComplaintService;
    }

    @GetMapping
    public ResponseEntity<List<ComplaintResponse>> listDepartmentComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(defaultValue = "newest") String sort,
            Authentication authentication) {
        return ResponseEntity.ok(
                departmentComplaintService.listDepartmentComplaints(authentication.getName(), status, sort)
        );
    }

    @PutMapping("/{id}/acknowledge")
    public ResponseEntity<ComplaintResponse> acknowledgeComplaint(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                departmentComplaintService.acknowledgeComplaint(id, authentication.getName())
        );
    }

    @PutMapping("/{id}/expected-resolution")
    public ResponseEntity<ComplaintResponse> updateExpectedResolution(
            @PathVariable Long id,
            @Valid @RequestBody UpdateExpectedResolutionRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                departmentComplaintService.updateExpectedResolution(id, request, authentication.getName())
        );
    }

    @PutMapping(value = "/{id}/resolve", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ComplaintResponse> resolveComplaint(
            @PathVariable Long id,
            @Valid @ModelAttribute ResolveComplaintRequest request,
            @RequestParam("photo") List<MultipartFile> photos,
            Authentication authentication) {
        if (photos == null || photos.size() != 1) {
            throw new BadRequestException("Exactly one photo is required");
        }
        return ResponseEntity.ok(
                departmentComplaintService.resolveComplaint(id, request, photos.get(0), authentication.getName())
        );
    }
}
