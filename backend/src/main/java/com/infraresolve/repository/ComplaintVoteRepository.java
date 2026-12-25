package com.infraresolve.repository;

import com.infraresolve.entity.ComplaintVote;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ComplaintVoteRepository extends JpaRepository<ComplaintVote, Long> {

    boolean existsByComplaintIdAndUserId(Long complaintId, Long userId);

    Optional<ComplaintVote> findByComplaintIdAndUserId(Long complaintId, Long userId);

    long countByComplaintId(Long complaintId);

    List<ComplaintVote> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @Query("SELECT v.complaint.id, COUNT(v) FROM ComplaintVote v WHERE v.complaint.id IN :complaintIds GROUP BY v.complaint.id")
    List<Object[]> countVotesByComplaintIds(@Param("complaintIds") List<Long> complaintIds);

    @Query("SELECT v.complaint.id FROM ComplaintVote v WHERE v.user.id = :userId AND v.complaint.id IN :complaintIds")
    List<Long> findVotedComplaintIdsByUserIdAndComplaintIds(
            @Param("userId") Long userId,
            @Param("complaintIds") List<Long> complaintIds);
}
