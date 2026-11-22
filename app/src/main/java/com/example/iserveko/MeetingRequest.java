package com.example.iserveko;

import com.google.firebase.firestore.DocumentId;

public class MeetingRequest {
    @DocumentId
    private String documentId;
    private String residentEmail;
    private String residentUid;
    private String residentName;
    private String meetingDate;
    private String meetingTime;
    private String purpose;
    private String status;
    private String requestDate;
    private String remarks;
    private String proposedDate;
    private String proposedTime;
    private int rescheduleCount;
    private String decidedBy;
    private String decidedAt;

    public MeetingRequest() {
        // Required for Firestore
    }

    public MeetingRequest(int id, String residentEmail, String residentName, String meetingDate,
                          String meetingTime, String purpose, String status, String requestDate,
                          String remarks, String proposedDate, String proposedTime,
                          int rescheduleCount, String decidedBy, String decidedAt) {
        this.documentId = String.valueOf(id);
        this.residentEmail = residentEmail != null ? residentEmail : "";
        this.residentUid = "";
        this.residentName = residentName != null ? residentName : "";
        this.meetingDate = meetingDate != null ? StatusColorUtil.formatRequestDate(meetingDate) : "";
        this.meetingTime = meetingTime != null ? meetingTime : "";
        this.purpose = purpose != null ? purpose : "";
        this.status = status != null ? status : "Pending";
        this.requestDate = requestDate != null ? StatusColorUtil.formatRequestDate(requestDate) : "";
        this.remarks = remarks != null ? remarks : "";
        this.proposedDate = proposedDate != null ? StatusColorUtil.formatRequestDate(proposedDate) : "";
        this.proposedTime = proposedTime != null ? proposedTime : "";
        this.rescheduleCount = rescheduleCount;
        this.decidedBy = decidedBy != null ? decidedBy : "";
        this.decidedAt = decidedAt != null ? decidedAt : "";
    }

    public MeetingRequest(String documentId, String residentEmail, String residentUid, String residentName, String meetingDate,
                          String meetingTime, String purpose, String status, String requestDate,
                          String remarks, String proposedDate, String proposedTime,
                          int rescheduleCount, String decidedBy, String decidedAt) {
        this.documentId = documentId;
        this.residentEmail = residentEmail != null ? residentEmail : "";
        this.residentUid = residentUid != null ? residentUid : "";
        this.residentName = residentName != null ? residentName : "";
        this.meetingDate = meetingDate != null ? StatusColorUtil.formatRequestDate(meetingDate) : "";
        this.meetingTime = meetingTime != null ? meetingTime : "";
        this.purpose = purpose != null ? purpose : "";
        this.status = status != null ? status : "Pending";
        this.requestDate = requestDate != null ? StatusColorUtil.formatRequestDate(requestDate) : "";
        this.remarks = remarks != null ? remarks : "";
        this.proposedDate = proposedDate != null ? StatusColorUtil.formatRequestDate(proposedDate) : "";
        this.proposedTime = proposedTime != null ? proposedTime : "";
        this.rescheduleCount = rescheduleCount;
        this.decidedBy = decidedBy != null ? decidedBy : "";
        this.decidedAt = decidedAt != null ? decidedAt : "";
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getId() { return documentId != null ? documentId.hashCode() : 0; }

    public String getResidentEmail() { return residentEmail; }
    public void setResidentEmail(String residentEmail) { this.residentEmail = residentEmail; }

    public String getResidentUid() { return residentUid; }
    public void setResidentUid(String residentUid) { this.residentUid = residentUid; }

    public String getResidentName() { return residentName; }
    public void setResidentName(String residentName) { this.residentName = residentName; }

    public String getMeetingDate() { return meetingDate; }
    public void setMeetingDate(String meetingDate) { this.meetingDate = meetingDate; }

    public String getMeetingTime() { return meetingTime; }
    public void setMeetingTime(String meetingTime) { this.meetingTime = meetingTime; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRequestDate() { return requestDate; }
    public void setRequestDate(String requestDate) { this.requestDate = requestDate; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getProposedDate() { return proposedDate; }
    public void setProposedDate(String proposedDate) { this.proposedDate = proposedDate; }

    public String getProposedTime() { return proposedTime; }
    public void setProposedTime(String proposedTime) { this.proposedTime = proposedTime; }

    public int getRescheduleCount() { return rescheduleCount; }
    public void setRescheduleCount(int rescheduleCount) { this.rescheduleCount = rescheduleCount; }

    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }

    public String getDecidedAt() { return decidedAt; }
    public void setDecidedAt(String decidedAt) { this.decidedAt = decidedAt; }
}
