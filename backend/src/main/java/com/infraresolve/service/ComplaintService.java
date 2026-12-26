package com.infraresolve.service;

import com.infraresolve.dto.ComplaintHistoryResponse;
import com.infraresolve.dto.ComplaintResponse;
import com.infraresolve.dto.ConfirmComplaintRequest;
import com.infraresolve.dto.CreateComplaintRequest;
import com.infraresolve.dto.ReopenComplaintRequest;
import com.infraresolve.dto.UpdateComplaintRequest;
import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintPriority;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.ConflictException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.repository.CategoryRepository;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.UserRepository;
import com.infraresolve.service.FileStorageService.StoredPhoto;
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
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository complaintHistoryRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final ComplaintVoteService complaintVoteService;

    public ComplaintService(
            ComplaintRepository complaintRepository,
            ComplaintHistoryRepository complaintHistoryRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            FileStorageService fileStorageService,
            ComplaintVoteService complaintVoteService) {
        this.complaintRepository = complaintRepository;
        this.complaintHistoryRepository = complaintHistoryRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
        this.complaintVoteService = complaintVoteService;
    }

    @Transactional
    public ComplaintResponse createComplaint(
            CreateComplaintRequest request,
            MultipartFile photo,
            String reporterEmail) {
        User reporter = loadActiveUser(reporterEmail);
        if (reporter.getRole() != Role.STUDENT && reporter.getRole() != Role.STAFF) {
            throw new AccessDeniedException("Only students and staff can report complaints");
        }

        Category category = loadActiveCategory(request.getCategoryId());
        Department mappedDepartment = category.getDepartment();
        if (mappedDepartment == null || !mappedDepartment.isActive()) {
            throw new ConflictException("Responsible department is currently inactive");
        }

        String storedPath = fileStorageService.storeBeforePhoto(photo);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        fileStorageService.deletePhoto(storedPath);
                    }
                }
            });
        }

        Complaint complaint = new Complaint(
                request.getTitle().trim(),
                request.getDescription().trim(),
                request.getLocation().trim(),
                reporter,
                category,
                null,
                storedPath
        );
        complaint.setStatus(ComplaintStatus.REPORTED);
        complaint.setPriority(ComplaintPriority.MEDIUM);

        Complaint savedComplaint = complaintRepository.saveAndFlush(complaint);

        ComplaintHistory reportedHistory = new ComplaintHistory(
                savedComplaint,
                reporter,
                ComplaintAction.REPORTED,
                null,
                ComplaintStatus.REPORTED,
                "Complaint reported."
        );
        complaintHistoryRepository.saveAndFlush(reportedHistory);

        savedComplaint.setDepartment(mappedDepartment);
        savedComplaint.setStatus(ComplaintStatus.ASSIGNED);
        savedComplaint = complaintRepository.saveAndFlush(savedComplaint);

        ComplaintHistory assignedHistory = new ComplaintHistory(
                savedComplaint,
                null,
                ComplaintAction.ASSIGNED,
                ComplaintStatus.REPORTED,
                ComplaintStatus.ASSIGNED,
                "Automatically assigned to the responsible department."
        );
        complaintHistoryRepository.saveAndFlush(assignedHistory);

        return ComplaintResponse.from(savedComplaint);
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getMyComplaints(String reporterEmail, ComplaintStatus status) {
        User reporter = loadActiveUser(reporterEmail);
        List<Complaint> complaints = status == null
                ? complaintRepository.findByReporterIdOrderByCreatedAtDescIdDesc(reporter.getId())
                : complaintRepository.findByReporterIdAndStatusOrderByCreatedAtDescIdDesc(reporter.getId(), status);

        return complaintVoteService.sortAndMapResponses(complaints, "newest");
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintDetails(Long complaintId, String userEmail) {
        User currentUser = loadActiveUser(userEmail);
        Complaint complaint = findAccessibleComplaint(complaintId, currentUser);
        return ComplaintResponse.from(complaint, complaintVoteService.getVoteCount(complaint.getId()));
    }

    @Transactional
    public ComplaintResponse updateComplaint(
            Long complaintId,
            UpdateComplaintRequest request,
            String reporterEmail) {
        User reporter = loadActiveUser(reporterEmail);
        if (reporter.getRole() != Role.STUDENT && reporter.getRole() != Role.STAFF) {
            throw new AccessDeniedException("Only students and staff can edit their complaints");
        }

        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (!complaint.getReporter().getId().equals(reporter.getId())) {
            throw new ResourceNotFoundException("Complaint not found");
        }

        if (complaint.getStatus() != ComplaintStatus.REPORTED
                || complaint.getDepartment() != null
                || complaint.getFirstResponseAt() != null) {
            throw new ConflictException("Complaint can no longer be edited");
        }

        Category category = loadActiveCategory(request.getCategoryId());

        complaint.setTitle(request.getTitle().trim());
        complaint.setDescription(request.getDescription().trim());
        complaint.setLocation(request.getLocation().trim());
        complaint.setCategory(category);

        Complaint updated = complaintRepository.saveAndFlush(complaint);
        return ComplaintResponse.from(updated, complaintVoteService.getVoteCount(updated.getId()));
    }

    @Transactional
    public ComplaintResponse confirmComplaint(
            Long complaintId,
            ConfirmComplaintRequest request,
            String reporterEmail) {
        User reporter = loadActiveUser(reporterEmail);
        if (reporter.getRole() != Role.STUDENT && reporter.getRole() != Role.STAFF) {
            throw new AccessDeniedException("Only students and staff can confirm complaint resolution");
        }

        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (!complaint.getReporter().getId().equals(reporter.getId())) {
            throw new ResourceNotFoundException("Complaint not found");
        }

        if (complaint.getStatus() != ComplaintStatus.RESOLVED) {
            throw new ConflictException("Only RESOLVED complaints can be confirmed");
        }

        verifyExpectedResolvedAt(complaint, request.getExpectedResolvedAt());

        complaint.setStatus(ComplaintStatus.CLOSED);
        complaint.setClosedAt(Instant.now());
        Complaint saved = complaintRepository.saveAndFlush(complaint);

        ComplaintHistory history = new ComplaintHistory(
                saved,
                reporter,
                ComplaintAction.CLOSED,
                ComplaintStatus.RESOLVED,
                ComplaintStatus.CLOSED,
                "Resolution confirmed by the original reporter."
        );
        complaintHistoryRepository.saveAndFlush(history);

        return ComplaintResponse.from(saved, complaintVoteService.getVoteCount(saved.getId()));
    }

    @Transactional
    public ComplaintResponse reopenComplaint(
            Long complaintId,
            ReopenComplaintRequest request,
            String reporterEmail) {
        User reporter = loadActiveUser(reporterEmail);
        if (reporter.getRole() != Role.STUDENT && reporter.getRole() != Role.STAFF) {
            throw new AccessDeniedException("Only students and staff can reopen complaints");
        }

        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (!complaint.getReporter().getId().equals(reporter.getId())) {
            throw new ResourceNotFoundException("Complaint not found");
        }

        if (complaint.getStatus() != ComplaintStatus.RESOLVED) {
            throw new ConflictException("Only RESOLVED complaints can be reopened");
        }

        verifyExpectedResolvedAt(complaint, request.getExpectedResolvedAt());

        if (complaint.getAfterPhotoPath() != null
                && !complaintHistoryRepository.existsByComplaintIdAndActionAndEvidencePhotoPath(
                        complaint.getId(), ComplaintAction.RESOLVED, complaint.getAfterPhotoPath())) {
            throw new ConflictException("Cannot reopen complaint because historical repair evidence is not linked");
        }

        complaint.setStatus(ComplaintStatus.REOPENED);
        complaint.setClosedAt(null);
        complaint.setResolvedAt(null);
        complaint.setResolutionNote(null);
        complaint.setAfterPhotoPath(null);
        complaint.setExpectedResolutionAt(null);

        Complaint saved = complaintRepository.saveAndFlush(complaint);

        ComplaintHistory history = new ComplaintHistory(
                saved,
                reporter,
                ComplaintAction.REOPENED,
                ComplaintStatus.RESOLVED,
                ComplaintStatus.REOPENED,
                request.getReason().trim()
        );
        complaintHistoryRepository.saveAndFlush(history);

        return ComplaintResponse.from(saved, complaintVoteService.getVoteCount(saved.getId()));
    }

    @Transactional(readOnly = true)
    public StoredPhoto getHistoryPhoto(Long complaintId, Long historyId, String userEmail) {
        User currentUser = loadActiveUser(userEmail);
        Complaint complaint = findAccessibleComplaint(complaintId, currentUser);

        ComplaintHistory history = complaintHistoryRepository
                .findByIdAndComplaintId(historyId, complaint.getId())
                .orElseThrow(() -> new ResourceNotFoundException("History evidence not found"));

        if (history.getAction() != ComplaintAction.RESOLVED
                || history.getEvidencePhotoPath() == null
                || history.getEvidencePhotoPath().isBlank()) {
            throw new ResourceNotFoundException("History evidence not found");
        }
        return fileStorageService.loadPhoto(history.getEvidencePhotoPath());
    }

    private void verifyExpectedResolvedAt(Complaint complaint, Instant expectedResolvedAt) {
        Instant currentResolvedAt = complaint.getResolvedAt();
        if (currentResolvedAt == null
                || expectedResolvedAt == null
                || !currentResolvedAt.truncatedTo(ChronoUnit.MICROS)
                        .equals(expectedResolvedAt.truncatedTo(ChronoUnit.MICROS))) {
            throw new ConflictException("Complaint resolution state is stale; refresh and retry");
        }
    }

    @Transactional(readOnly = true)
    public StoredPhoto getBeforePhoto(Long complaintId, String userEmail) {
        User currentUser = loadActiveUser(userEmail);
        Complaint complaint = findAccessibleComplaint(complaintId, currentUser);
        return fileStorageService.loadPhoto(complaint.getBeforePhotoPath());
    }

    @Transactional(readOnly = true)
    public StoredPhoto getAfterPhoto(Long complaintId, String userEmail) {
        User currentUser = loadActiveUser(userEmail);
        Complaint complaint = findAccessibleComplaint(complaintId, currentUser);
        if (complaint.getAfterPhotoPath() == null || complaint.getAfterPhotoPath().isBlank()) {
            throw new ResourceNotFoundException("After-photo not found");
        }
        return fileStorageService.loadPhoto(complaint.getAfterPhotoPath());
    }

    @Transactional(readOnly = true)
    public List<ComplaintHistoryResponse> getComplaintHistory(Long complaintId, String userEmail) {
        User currentUser = loadActiveUser(userEmail);
        Complaint complaint = findAccessibleComplaint(complaintId, currentUser);

        return complaintHistoryRepository
                .findByComplaintIdOrderByCreatedAtAscIdAsc(complaint.getId())
                .stream()
                .map(ComplaintHistoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> listAllComplaints(ComplaintStatus status, Long categoryId, String sort) {
        List<Complaint> complaints;
        if (status != null && categoryId != null) {
            complaints = complaintRepository.findByStatusAndCategoryIdOrderByCreatedAtDescIdDesc(status, categoryId);
        } else if (status != null) {
            complaints = complaintRepository.findByStatusOrderByCreatedAtDescIdDesc(status);
        } else if (categoryId != null) {
            complaints = complaintRepository.findByCategoryIdOrderByCreatedAtDescIdDesc(categoryId);
        } else {
            complaints = complaintRepository.findAllByOrderByCreatedAtDescIdDesc();
        }
        return complaintVoteService.sortAndMapResponses(complaints, sort);
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> listEscalatedComplaints(ComplaintStatus status, Long categoryId) {
        if (categoryId != null && categoryId <= 0) {
            throw new BadRequestException("categoryId must be a positive number");
        }
        List<Complaint> complaints;
        if (status != null && categoryId != null) {
            complaints = complaintRepository
                    .findByEscalatedAtIsNotNullAndStatusAndCategoryIdOrderByEscalatedAtDescIdDesc(status, categoryId);
        } else if (status != null) {
            complaints = complaintRepository
                    .findByEscalatedAtIsNotNullAndStatusOrderByEscalatedAtDescIdDesc(status);
        } else if (categoryId != null) {
            complaints = complaintRepository
                    .findByEscalatedAtIsNotNullAndCategoryIdOrderByEscalatedAtDescIdDesc(categoryId);
        } else {
            complaints = complaintRepository.findByEscalatedAtIsNotNullOrderByEscalatedAtDescIdDesc();
        }
        return complaintVoteService.sortAndMapResponses(complaints, "newest");
    }

    private User loadActiveUser(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isActive()) {
            throw new AccessDeniedException("Account is inactive");
        }
        return user;
    }

    private Category loadActiveCategory(Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (!category.isActive()) {
            throw new BadRequestException("Selected category is inactive");
        }
        return category;
    }

    private Complaint findAccessibleComplaint(Long complaintId, User currentUser) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        Role role = currentUser.getRole();
        if (role == Role.ADMIN) {
            return complaint;
        }
        if (role == Role.STUDENT || role == Role.STAFF) {
            if (complaint.getReporter().getId().equals(currentUser.getId())) {
                return complaint;
            }
            throw new ResourceNotFoundException("Complaint not found");
        }
        if (role == Role.DEPARTMENT_OFFICIAL) {
            if (currentUser.getDepartment() == null || !currentUser.getDepartment().isActive()) {
                throw new ConflictException("Assigned department is inactive or missing");
            }
            if (complaint.getDepartment() != null
                    && complaint.getDepartment().getId().equals(currentUser.getDepartment().getId())) {
                return complaint;
            }
            throw new ResourceNotFoundException("Complaint not found");
        }

        throw new ResourceNotFoundException("Complaint not found");
    }
}
