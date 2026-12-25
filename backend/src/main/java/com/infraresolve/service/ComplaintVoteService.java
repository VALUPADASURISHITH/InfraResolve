package com.infraresolve.service;

import com.infraresolve.dto.ComplaintResponse;
import com.infraresolve.dto.ComplaintVoteResponse;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintVote;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.ConflictException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.ComplaintVoteRepository;
import com.infraresolve.repository.UserRepository;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComplaintVoteService {

    public static final Set<ComplaintStatus> ELIGIBLE_STATUSES = Set.of(
            ComplaintStatus.REPORTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.REOPENED
    );

    private final ComplaintRepository complaintRepository;
    private final ComplaintVoteRepository complaintVoteRepository;
    private final UserRepository userRepository;

    public ComplaintVoteService(
            ComplaintRepository complaintRepository,
            ComplaintVoteRepository complaintVoteRepository,
            UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.complaintVoteRepository = complaintVoteRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ComplaintVoteResponse castVote(Long complaintId, String userEmail) {
        User voter = loadActiveStudentOrStaff(userEmail);

        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (!ELIGIBLE_STATUSES.contains(complaint.getStatus())) {
            throw new ConflictException("Voting is only allowed on active complaints");
        }

        if (complaint.getReporter().getId().equals(voter.getId())) {
            throw new ConflictException("You cannot vote on your own complaint.");
        }

        if (complaintVoteRepository.existsByComplaintIdAndUserId(complaintId, voter.getId())) {
            throw new ConflictException("You have already voted on this complaint");
        }

        try {
            complaintVoteRepository.saveAndFlush(new ComplaintVote(complaint, voter));
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("You have already voted on this complaint");
        }

        long voteCount = complaintVoteRepository.countByComplaintId(complaintId);
        return new ComplaintVoteResponse(complaintId, voteCount, voteCount + 1L, true);
    }

    @Transactional
    public ComplaintVoteResponse removeVote(Long complaintId, String userEmail) {
        User voter = loadActiveStudentOrStaff(userEmail);

        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (!ELIGIBLE_STATUSES.contains(complaint.getStatus())) {
            throw new ConflictException("Votes cannot be removed after a complaint is resolved or closed");
        }

        ComplaintVote vote = complaintVoteRepository.findByComplaintIdAndUserId(complaintId, voter.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vote not found"));

        complaintVoteRepository.delete(vote);
        complaintVoteRepository.flush();

        long voteCount = complaintVoteRepository.countByComplaintId(complaintId);
        return new ComplaintVoteResponse(complaintId, voteCount, voteCount + 1L, false);
    }

    public Map<Long, Long> getVoteCountsByComplaintIds(List<Complaint> complaints) {
        if (complaints.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = complaints.stream().map(Complaint::getId).toList();
        List<Object[]> rows = complaintVoteRepository.countVotesByComplaintIds(ids);
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    public long getVoteCount(Long complaintId) {
        return complaintVoteRepository.countByComplaintId(complaintId);
    }

    public List<ComplaintResponse> sortAndMapResponses(List<Complaint> complaints, String sort) {
        String normalizedSort = (sort == null || sort.isBlank()) ? "newest" : sort.trim().toLowerCase(Locale.ROOT);
        if (!"newest".equals(normalizedSort) && !"most-voted".equals(normalizedSort)) {
            throw new BadRequestException("Invalid sort parameter. Supported values: newest, most-voted");
        }

        Map<Long, Long> voteCounts = getVoteCountsByComplaintIds(complaints);
        List<ComplaintResponse> responses = complaints.stream()
                .map(c -> ComplaintResponse.from(c, voteCounts.getOrDefault(c.getId(), 0L)))
                .toList();

        if ("most-voted".equals(normalizedSort)) {
            return responses.stream()
                    .sorted(Comparator.comparingLong(ComplaintResponse::getVoteCount).reversed()
                            .thenComparing(ComplaintResponse::getCreatedAt, Comparator.reverseOrder())
                            .thenComparing(ComplaintResponse::getId, Comparator.reverseOrder()))
                    .toList();
        }
        return responses;
    }

    private User loadActiveStudentOrStaff(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isActive()) {
            throw new AccessDeniedException("Account is inactive");
        }
        if (user.getRole() != Role.STUDENT && user.getRole() != Role.STAFF) {
            throw new AccessDeniedException("Only students and staff can vote on complaints");
        }
        return user;
    }
}
