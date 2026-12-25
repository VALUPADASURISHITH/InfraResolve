package com.infraresolve.repository;

import com.infraresolve.entity.Complaint;
import com.infraresolve.enums.ComplaintStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findByReporterId(Long reporterId);

    List<Complaint> findByDepartmentId(Long departmentId);

    List<Complaint> findByStatus(ComplaintStatus status);
}
