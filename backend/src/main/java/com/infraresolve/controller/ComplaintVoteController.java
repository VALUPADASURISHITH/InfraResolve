package com.infraresolve.controller;

import com.infraresolve.dto.ComplaintVoteResponse;
import com.infraresolve.service.ComplaintVoteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/complaints/{id}/votes")
public class ComplaintVoteController {

    private final ComplaintVoteService complaintVoteService;

    public ComplaintVoteController(ComplaintVoteService complaintVoteService) {
        this.complaintVoteService = complaintVoteService;
    }

    @PostMapping
    public ResponseEntity<ComplaintVoteResponse> castVote(
            @PathVariable Long id,
            Authentication authentication) {
        ComplaintVoteResponse response = complaintVoteService.castVote(id, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping
    public ResponseEntity<ComplaintVoteResponse> removeVote(
            @PathVariable Long id,
            Authentication authentication) {
        ComplaintVoteResponse response = complaintVoteService.removeVote(id, authentication.getName());
        return ResponseEntity.ok(response);
    }
}
