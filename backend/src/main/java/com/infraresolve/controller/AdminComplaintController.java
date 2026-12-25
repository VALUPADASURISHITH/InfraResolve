package com.infraresolve.controller;

import com.infraresolve.dto.ComplaintResponse;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.service.ComplaintService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/complaints")
public class AdminComplaintController {

    private final ComplaintService complaintService;

    public AdminComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping
    public ResponseEntity<List<ComplaintResponse>> listAllComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "newest") String sort) {
        return ResponseEntity.ok(complaintService.listAllComplaints(status, categoryId, sort));
    }

    @GetMapping("/escalated")
    public ResponseEntity<List<ComplaintResponse>> listEscalatedComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Long categoryId) {
        return ResponseEntity.ok(complaintService.listEscalatedComplaints(status, categoryId));
    }
}
