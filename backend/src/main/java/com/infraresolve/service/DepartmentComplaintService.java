package com.infraresolve.service;

import com.infraresolve.dto.ComplaintResponse;
import com.infraresolve.dto.ResolveComplaintRequest;
import com.infraresolve.dto.UpdateExpectedResolutionRequest;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.ConflictException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DepartmentComplaintService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository complaintHistoryRepository;
    private final UserRepository userRepository;
    private final ComplaintVoteService complaintVoteService;
    private final FileStorageService fileStorageService;

    public DepartmentComplaintService(
            ComplaintRepository complaintRepository,
            ComplaintHistoryRepository complaintHistoryRepository,
            UserRepository userRepository,
            ComplaintVoteService complaintVoteService,
            FileStorageService fileStorageService) {
        this.complaintRepository = complaintRepository;
        this.complaintHistoryRepository = complaintHistoryRepository;
        this.userRepository = userRepository;
        this.complaintVoteService = complaintVoteService;
        this.fileStorageService = fileStorageService;
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> listDepartmentComplaints(
            String officialEmail,
            ComplaintStatus status,
            String sort) {
        User official = loadActiveOfficialWithActiveDepartment(officialEmail);
        Long departmentId = official.getDepartment().getId();

        List<Complaint> complaints = status == null
                ? complaintRepository.findByDepartmentIdOrderByCreatedAtDescIdDesc(departmentId)
                : complaintRepository.findByDepartmentIdAndStatusOrderByCreatedAtDescIdDesc(departmentId, status);

        return complaintVoteService.sortAndMapResponses(complaints, sort);
    }

    @Transactional
    public ComplaintResponse acknowledgeComplaint(Long complaintId, String officialEmail) {
        User official = loadActiveOfficialWithActiveDepartment(officialEmail);
        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        verifyDepartmentAccess(complaint, official.getDepartment());

        ComplaintStatus currentStatus = complaint.getStatus();
        ComplaintStatus oldStatus;
        String historyNote;
        if (currentStatus == ComplaintStatus.ASSIGNED) {
            if (complaint.getFirstResponseAt() != null) {
                throw new ConflictException("Complaint cannot be acknowledged in its current state");
            }
            complaint.setFirstResponseAt(Instant.now());
            oldStatus = ComplaintStatus.ASSIGNED;
            historyNote = "Complaint acknowledged by department official.";
        } else if (currentStatus == ComplaintStatus.REOPENED) {
            oldStatus = ComplaintStatus.REOPENED;
            historyNote = "Reopened complaint acknowledged by department official.";
        } else {
            throw new ConflictException("Complaint cannot be acknowledged in its current state");
        }

        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        Complaint saved = complaintRepository.saveAndFlush(complaint);

        ComplaintHistory history = new ComplaintHistory(
                saved,
                official,
                ComplaintAction.ACKNOWLEDGED,
                oldStatus,
                ComplaintStatus.IN_PROGRESS,
                historyNote
        );
        complaintHistoryRepository.saveAndFlush(history);

        return ComplaintResponse.from(saved, complaintVoteService.getVoteCount(saved.getId()));
    }

    @Transactional
    public ComplaintResponse updateExpectedResolution(
            Long complaintId,
            UpdateExpectedResolutionRequest request,
            String officialEmail) {
        User official = loadActiveOfficialWithActiveDepartment(officialEmail);
        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        verifyDepartmentAccess(complaint, official.getDepartment());

        if (complaint.getStatus() != ComplaintStatus.IN_PROGRESS) {
            throw new ConflictException("Expected resolution date can only be updated for IN_PROGRESS complaints");
        }

        Instant previousDate = complaint.getExpectedResolutionAt();
        Instant newDate = request.getExpectedResolutionAt();

        complaint.setExpectedResolutionAt(newDate);
        Complaint saved = complaintRepository.saveAndFlush(complaint);

        String note = previousDate == null
                ? "Expected resolution date set to " + newDate + "."
                : "Expected resolution date updated from " + previousDate + " to " + newDate + ".";

        ComplaintHistory history = new ComplaintHistory(
                saved,
                official,
                ComplaintAction.EXPECTED_DATE_UPDATED,
                ComplaintStatus.IN_PROGRESS,
                ComplaintStatus.IN_PROGRESS,
                note
        );
        complaintHistoryRepository.saveAndFlush(history);

        return ComplaintResponse.from(saved, complaintVoteService.getVoteCount(saved.getId()));
    }

    @Transactional
    public ComplaintResponse resolveComplaint(
            Long complaintId,
            ResolveComplaintRequest request,
            MultipartFile photo,
            String officialEmail) {
        User official = loadActiveOfficialWithActiveDepartment(officialEmail);
        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        verifyDepartmentAccess(complaint, official.getDepartment());

        if (complaint.getStatus() != ComplaintStatus.IN_PROGRESS) {
            throw new ConflictException("Only IN_PROGRESS complaints can be resolved");
        }

        String trimmedNote = request.getResolutionNote().trim();
        String storedAfterPath = fileStorageService.storeAfterPhoto(photo);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        fileStorageService.deletePhoto(storedAfterPath);
                    }
                }
            });
        }

        complaint.setStatus(ComplaintStatus.RESOLVED);
        complaint.setAfterPhotoPath(storedAfterPath);
        complaint.setResolutionNote(trimmedNote);
        complaint.setResolvedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));

        Complaint saved = complaintRepository.saveAndFlush(complaint);

        ComplaintHistory history = new ComplaintHistory(
                saved,
                official,
                ComplaintAction.RESOLVED,
                ComplaintStatus.IN_PROGRESS,
                ComplaintStatus.RESOLVED,
                trimmedNote
        );
        history.setEvidencePhotoPath(storedAfterPath);
        complaintHistoryRepository.saveAndFlush(history);

        return ComplaintResponse.from(saved, complaintVoteService.getVoteCount(saved.getId()));
    }

    private User loadActiveOfficialWithActiveDepartment(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User official = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!official.isActive()) {
            throw new AccessDeniedException("Account is inactive");
        }
        if (official.getRole() != Role.DEPARTMENT_OFFICIAL) {
            throw new AccessDeniedException("Only department officials can access this resource");
        }
        Department department = official.getDepartment();
        if (department == null || !department.isActive()) {
            throw new ConflictException("Assigned department is inactive or missing");
        }
        return official;
    }

    private void verifyDepartmentAccess(Complaint complaint, Department officialDepartment) {
        if (complaint.getDepartment() == null
                || !complaint.getDepartment().getId().equals(officialDepartment.getId())) {
            throw new ResourceNotFoundException("Complaint not found");
        }
    }
}
