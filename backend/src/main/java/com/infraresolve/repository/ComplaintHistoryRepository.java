package com.infraresolve.repository;

import com.infraresolve.entity.ComplaintHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintHistoryRepository extends JpaRepository<ComplaintHistory, Long> {

    List<ComplaintHistory> findByComplaintIdOrderByCreatedAtAscIdAsc(Long complaintId);
}
