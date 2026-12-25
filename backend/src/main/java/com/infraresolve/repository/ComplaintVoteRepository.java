package com.infraresolve.repository;

import com.infraresolve.entity.ComplaintVote;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintVoteRepository extends JpaRepository<ComplaintVote, Long> {

    boolean existsByComplaintIdAndUserId(Long complaintId, Long userId);

    long countByComplaintId(Long complaintId);
}
