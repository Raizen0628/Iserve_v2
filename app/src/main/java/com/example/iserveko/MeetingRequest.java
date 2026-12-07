package com.example.iserveko;

import android.util.Log;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MeetingRequest {
    private static final String TAG = "MeetingRequest";

    @DocumentId
    private String documentId;
    private String residentEmail;
    @PropertyName("uid")
    private String residentUid;
    @PropertyName("residentUid")
    private String legacyResidentUid;
    private String residentName;
    private Object meetingDate;
    private Object meetingTime;
    private String purpose;
    private String status;
    private Object requestDate;
    @PropertyName("officialRemarks")
    private String remarks;
    @PropertyName("remarks")
    private String legacyRemarks;
    private Object proposedDate;
    private Object proposedTime;
    @PropertyName("rescheduleCount")
    private Object rescheduleCount;
    private String decidedBy;
    private Object decidedAt;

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

    public static MeetingRequest fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        try {
            MeetingRequest req = doc.toObject(MeetingRequest.class);
            if (req != null) {
                if (req.getDocumentId() == null || req.getDocumentId().isEmpty()) {
                    req.setDocumentId(doc.getId());
                }
                return req;
            }
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual MeetingRequest parsing for doc " + doc.getId(), e);
        }

        MeetingRequest fallback = new MeetingRequest();
        fallback.setDocumentId(doc.getId());
        fallback.setResidentEmail(asString(doc.get("residentEmail")));
        String uid = asString(doc.get("uid"));
        if (uid.isEmpty()) uid = asString(doc.get("residentUid"));
        fallback.setResidentUid(uid);
        fallback.setResidentName(asString(doc.get("residentName")));
        fallback.setMeetingDate(doc.get("meetingDate"));
        fallback.setMeetingTime(doc.get("meetingTime"));
        fallback.setPurpose(asString(doc.get("purpose")));
        String st = asString(doc.get("status"));
        fallback.setStatus(st.isEmpty() ? "Pending" : st);
        fallback.setRequestDate(doc.get("requestDate"));
        String rem = asString(doc.get("officialRemarks"));
        if (rem.isEmpty()) rem = asString(doc.get("remarks"));
        fallback.setRemarks(rem);
        fallback.setProposedDate(doc.get("proposedDate"));
        fallback.setProposedTime(doc.get("proposedTime"));
        fallback.setRescheduleCountRaw(doc.get("rescheduleCount"));
        fallback.setDecidedBy(asString(doc.get("decidedBy")));
        fallback.setDecidedAt(doc.get("decidedAt"));
        return fallback;
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    @Exclude
    public int getId() { return documentId != null ? documentId.hashCode() : 0; }

    public String getResidentEmail() { return residentEmail != null ? residentEmail : ""; }
    public void setResidentEmail(String residentEmail) { this.residentEmail = residentEmail; }

    @PropertyName("uid")
    public String getResidentUid() {
        if (residentUid != null && !residentUid.trim().isEmpty()) return residentUid.trim();
        if (legacyResidentUid != null && !legacyResidentUid.trim().isEmpty()) return legacyResidentUid.trim();
        return "";
    }
    @PropertyName("uid")
    public void setResidentUid(String residentUid) { this.residentUid = residentUid; }

    @PropertyName("residentUid")
    public String getLegacyResidentUid() { return legacyResidentUid; }
    @PropertyName("residentUid")
    public void setLegacyResidentUid(String legacyResidentUid) { this.legacyResidentUid = legacyResidentUid; }

    public String getResidentName() { return residentName != null ? residentName : ""; }
    public void setResidentName(String residentName) { this.residentName = residentName; }

    public String getMeetingDate() { return parseDateObj(meetingDate); }
    public void setMeetingDate(Object meetingDate) { this.meetingDate = meetingDate; }

    public String getMeetingTime() { return parseTextObj(meetingTime); }
    public void setMeetingTime(Object meetingTime) { this.meetingTime = meetingTime; }

    public String getPurpose() { return purpose != null ? purpose : ""; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getStatus() { return status != null && !status.trim().isEmpty() ? status : "Pending"; }
    public void setStatus(String status) { this.status = status; }

    public String getRequestDate() { return parseDateObj(requestDate); }
    public void setRequestDate(Object requestDate) { this.requestDate = requestDate; }

    @PropertyName("officialRemarks")
    public String getRemarks() {
        if (remarks != null && !remarks.trim().isEmpty()) return remarks;
        if (legacyRemarks != null && !legacyRemarks.trim().isEmpty()) return legacyRemarks;
        return "";
    }
    @PropertyName("officialRemarks")
    public void setRemarks(String remarks) { this.remarks = remarks; }

    @PropertyName("remarks")
    public String getLegacyRemarks() { return legacyRemarks; }
    @PropertyName("remarks")
    public void setLegacyRemarks(String legacyRemarks) { this.legacyRemarks = legacyRemarks; }

    public String getProposedDate() { return parseDateObj(proposedDate); }
    public void setProposedDate(Object proposedDate) { this.proposedDate = proposedDate; }

    public String getProposedTime() { return parseTextObj(proposedTime); }
    public void setProposedTime(Object proposedTime) { this.proposedTime = proposedTime; }

    @Exclude
    public int getRescheduleCount() { return parseIntObj(rescheduleCount); }
    @Exclude
    public void setRescheduleCount(int rescheduleCount) { this.rescheduleCount = rescheduleCount; }

    @PropertyName("rescheduleCount")
    public Object getRescheduleCountRaw() { return rescheduleCount; }
    @PropertyName("rescheduleCount")
    public void setRescheduleCountRaw(Object rescheduleCount) { this.rescheduleCount = rescheduleCount; }

    public String getDecidedBy() { return decidedBy != null ? decidedBy : ""; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }

    public String getDecidedAt() { return parseDateTimeObj(decidedAt); }
    public void setDecidedAt(Object decidedAt) { this.decidedAt = decidedAt; }

    private static String asString(Object obj) {
        return obj != null ? obj.toString().trim() : "";
    }

    static String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        if (obj instanceof Date) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format((Date) obj);
        }
        return obj.toString();
    }

    static String parseDateTimeObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        if (obj instanceof Date) {
            return new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format((Date) obj);
        }
        return obj.toString();
    }

    static String parseTextObj(Object obj) {
        return obj != null ? obj.toString() : "";
    }

    static int parseIntObj(Object obj) {
        if (obj == null) return 0;
        if (obj instanceof Number) return ((Number) obj).intValue();
        try {
            String s = obj.toString().trim();
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
