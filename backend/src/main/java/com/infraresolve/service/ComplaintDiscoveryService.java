package com.infraresolve.service;

import com.infraresolve.dto.ComplaintDiscoveryResponse;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintVote;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.ComplaintVoteRepository;
import com.infraresolve.repository.UserRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComplaintDiscoveryService {

    private static final int MAX_DISCOVERY_RESULTS = 100;
    private static final List<ComplaintStatus> ELIGIBLE_STATUS_LIST = List.of(
            ComplaintStatus.REPORTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.REOPENED
    );

    private final ComplaintRepository complaintRepository;
    private final ComplaintVoteRepository complaintVoteRepository;
    private final ComplaintVoteService complaintVoteService;
    private final UserRepository userRepository;

    public ComplaintDiscoveryService(
            ComplaintRepository complaintRepository,
            ComplaintVoteRepository complaintVoteRepository,
            ComplaintVoteService complaintVoteService,
            UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.complaintVoteRepository = complaintVoteRepository;
        this.complaintVoteService = complaintVoteService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<ComplaintDiscoveryResponse> discoverActiveComplaints(
            String userEmail,
            Long categoryId,
            String location,
            String keyword) {
        User currentUser = loadActiveStudentOrStaff(userEmail);

        if (categoryId != null && categoryId <= 0) {
            throw new BadRequestException("Category ID must be a positive number");
        }

        String locationPattern = buildSearchPattern(location, 255, "Location filter must not exceed 255 characters");
        String keywordPattern = buildSearchPattern(keyword, 150, "Keyword filter must not exceed 150 characters");

        List<Complaint> complaints = complaintRepository.discoverActiveComplaints(
                ELIGIBLE_STATUS_LIST,
                categoryId,
                locationPattern,
                keywordPattern,
                PageRequest.of(0, MAX_DISCOVERY_RESULTS)
        );

        if (complaints.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> voteCounts = complaintVoteService.getVoteCountsByComplaintIds(complaints);
        List<Long> complaintIds = complaints.stream().map(Complaint::getId).toList();
        Set<Long> votedIds = new HashSet<>(
                complaintVoteRepository.findVotedComplaintIdsByUserIdAndComplaintIds(currentUser.getId(), complaintIds)
        );

        return complaints.stream()
                .map(c -> ComplaintDiscoveryResponse.from(
                        c,
                        voteCounts.getOrDefault(c.getId(), 0L),
                        votedIds.contains(c.getId()),
                        c.getReporter().getId().equals(currentUser.getId())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplaintDiscoveryResponse> getMyVotedComplaints(String userEmail) {
        User currentUser = loadActiveStudentOrStaff(userEmail);

        List<ComplaintVote> votes = complaintVoteRepository.findByUserIdOrderByCreatedAtDescIdDesc(currentUser.getId());
        if (votes.isEmpty()) {
            return List.of();
        }

        List<Complaint> complaints = votes.stream().map(ComplaintVote::getComplaint).toList();
        Map<Long, Long> voteCounts = complaintVoteService.getVoteCountsByComplaintIds(complaints);

        return complaints.stream()
                .map(c -> ComplaintDiscoveryResponse.from(
                        c,
                        voteCounts.getOrDefault(c.getId(), 0L),
                        true,
                        c.getReporter().getId().equals(currentUser.getId())
                ))
                .toList();
    }

    private String buildSearchPattern(String rawInput, int maxLength, String lengthErrorMessage) {
        if (rawInput == null) {
            return "";
        }
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(lengthErrorMessage);
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    private User loadActiveStudentOrStaff(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isActive()) {
            throw new AccessDeniedException("Account is inactive");
        }
        if (user.getRole() != Role.STUDENT && user.getRole() != Role.STAFF) {
            throw new AccessDeniedException("Only students and staff can discover or track voted complaints");
        }
        return user;
    }
}
