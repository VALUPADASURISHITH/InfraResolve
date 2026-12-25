package com.infraresolve.repository;

import com.infraresolve.entity.Complaint;
import com.infraresolve.enums.ComplaintStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findByReporterId(Long reporterId);

    List<Complaint> findByReporterIdOrderByCreatedAtDescIdDesc(Long reporterId);

    List<Complaint> findByReporterIdAndStatusOrderByCreatedAtDescIdDesc(Long reporterId, ComplaintStatus status);

    List<Complaint> findByDepartmentId(Long departmentId);

    List<Complaint> findByDepartmentIdOrderByCreatedAtDescIdDesc(Long departmentId);

    List<Complaint> findByDepartmentIdAndStatusOrderByCreatedAtDescIdDesc(Long departmentId, ComplaintStatus status);

    List<Complaint> findByStatus(ComplaintStatus status);

    List<Complaint> findAllByOrderByCreatedAtDescIdDesc();

    List<Complaint> findByStatusOrderByCreatedAtDescIdDesc(ComplaintStatus status);

    List<Complaint> findByCategoryIdOrderByCreatedAtDescIdDesc(Long categoryId);

    List<Complaint> findByStatusAndCategoryIdOrderByCreatedAtDescIdDesc(ComplaintStatus status, Long categoryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Complaint c WHERE c.id = :id")
    Optional<Complaint> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT c FROM Complaint c "
            + "WHERE c.status IN :statuses "
            + "AND (:categoryId IS NULL OR c.category.id = :categoryId) "
            + "AND (:locationPattern = '' OR LOWER(c.location) LIKE :locationPattern ESCAPE '!') "
            + "AND (:keywordPattern = '' OR LOWER(c.title) LIKE :keywordPattern ESCAPE '!') "
            + "ORDER BY c.createdAt DESC, c.id DESC")
    List<Complaint> discoverActiveComplaints(
            @Param("statuses") List<ComplaintStatus> statuses,
            @Param("categoryId") Long categoryId,
            @Param("locationPattern") String locationPattern,
            @Param("keywordPattern") String keywordPattern,
            Pageable pageable);

    @Query("SELECT c.id FROM Complaint c "
            + "WHERE c.status IN :statuses "
            + "AND c.firstResponseAt IS NULL "
            + "AND c.escalatedAt IS NULL "
            + "AND c.createdAt <= :cutoff "
            + "ORDER BY c.createdAt ASC, c.id ASC")
    List<Long> findEscalationCandidateIds(
            @Param("statuses") List<ComplaintStatus> statuses,
            @Param("cutoff") Instant cutoff,
            Pageable pageable);

    List<Complaint> findByEscalatedAtIsNotNullOrderByEscalatedAtDescIdDesc();

    List<Complaint> findByEscalatedAtIsNotNullAndStatusOrderByEscalatedAtDescIdDesc(ComplaintStatus status);

    List<Complaint> findByEscalatedAtIsNotNullAndCategoryIdOrderByEscalatedAtDescIdDesc(Long categoryId);

    List<Complaint> findByEscalatedAtIsNotNullAndStatusAndCategoryIdOrderByEscalatedAtDescIdDesc(
            ComplaintStatus status,
            Long categoryId);
}
