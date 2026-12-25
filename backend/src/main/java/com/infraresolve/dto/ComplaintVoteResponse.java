package com.infraresolve.dto;

public class ComplaintVoteResponse {

    private final Long complaintId;
    private final long voteCount;
    private final long affectedUserCount;
    private final boolean votedByMe;

    public ComplaintVoteResponse(
            Long complaintId,
            long voteCount,
            long affectedUserCount,
            boolean votedByMe) {
        this.complaintId = complaintId;
        this.voteCount = voteCount;
        this.affectedUserCount = affectedUserCount;
        this.votedByMe = votedByMe;
    }

    public Long getComplaintId() {
        return complaintId;
    }

    public long getVoteCount() {
        return voteCount;
    }

    public long getAffectedUserCount() {
        return affectedUserCount;
    }

    public boolean isVotedByMe() {
        return votedByMe;
    }
}
