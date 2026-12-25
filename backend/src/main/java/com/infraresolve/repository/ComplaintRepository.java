package com.infraresolve.repository;

import com.infraresolve.entity.Complaint;
import com.infraresolve.enums.ComplaintStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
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
}
