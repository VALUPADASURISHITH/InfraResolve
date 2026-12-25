package com.infraresolve.repository;

import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.enums.ComplaintAction;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintHistoryRepository extends JpaRepository<ComplaintHistory, Long> {

    List<ComplaintHistory> findByComplaintIdOrderByCreatedAtAscIdAsc(Long complaintId);

    Optional<ComplaintHistory> findByIdAndComplaintId(Long id, Long complaintId);

    boolean existsByComplaintIdAndActionAndEvidencePhotoPath(
            Long complaintId,
            ComplaintAction action,
            String evidencePhotoPath);
}
