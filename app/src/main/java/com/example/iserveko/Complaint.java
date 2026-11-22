package com.example.iserveko;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.PropertyName;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * Data model for resident complaints, reports, and feedback stored in Firestore.
 */
public class Complaint implements Serializable {
    @DocumentId
    private String id;
    private String Category;
    private String Subject;
    private String Description;
    private String Location;
    private String Status;
    private String ResidentEmail;
    private String ResidentName;
    private String ResidentUid;
    private String ResidentPhone;
    private String ResidentAddress;
    private String OfficialRemarks;
    private String decidedAt;
    private String decidedBy;
    private Timestamp SubmittedAt;
    private boolean isReport;

    public Complaint() {
        // Required for Firestore deserialization
    }

    @DocumentId
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    @PropertyName("Category")
    public String getCategory() {
        return Category != null ? Category : "";
    }

    @PropertyName("Category")
    public void setCategory(String category) {
        Category = category;
    }

    @PropertyName("Subject")
    public String getSubject() {
        return Subject != null ? Subject : "";
    }

    @PropertyName("Subject")
    public void setSubject(String subject) {
        Subject = subject;
    }

    @PropertyName("Description")
    public String getDescription() {
        return Description != null ? Description : "";
    }

    @PropertyName("Description")
    public void setDescription(String description) {
        Description = description;
    }

    @PropertyName("Location")
    public String getLocation() {
        return Location != null ? Location : "";
    }

    @PropertyName("Location")
    public void setLocation(String location) {
        Location = location;
    }

    @PropertyName("Status")
    public String getStatus() {
        return Status != null ? Status : "Pending";
    }

    @PropertyName("Status")
    public void setStatus(String status) {
        Status = status;
    }

    @PropertyName("ResidentEmail")
    public String getResidentEmail() {
        return ResidentEmail != null ? ResidentEmail : "";
    }

    @PropertyName("ResidentEmail")
    public void setResidentEmail(String residentEmail) {
        ResidentEmail = residentEmail;
    }

    @PropertyName("ResidentName")
    public String getResidentName() {
        return ResidentName != null ? ResidentName : "";
    }

    @PropertyName("ResidentName")
    public void setResidentName(String residentName) {
        ResidentName = residentName;
    }

    @PropertyName("ResidentUid")
    public String getResidentUid() {
        return ResidentUid != null ? ResidentUid : "";
    }

    @PropertyName("ResidentUid")
    public void setResidentUid(String residentUid) {
        ResidentUid = residentUid;
    }

    @PropertyName("ResidentPhone")
    public String getResidentPhone() {
        return ResidentPhone != null ? ResidentPhone : "";
    }

    @PropertyName("ResidentPhone")
    public void setResidentPhone(String residentPhone) {
        ResidentPhone = residentPhone;
    }

    @PropertyName("ResidentAddress")
    public String getResidentAddress() {
        return ResidentAddress != null ? ResidentAddress : "";
    }

    @PropertyName("ResidentAddress")
    public void setResidentAddress(String residentAddress) {
        ResidentAddress = residentAddress;
    }

    @PropertyName("OfficialRemarks")
    public String getOfficialRemarks() {
        return OfficialRemarks != null ? OfficialRemarks : "";
    }

    @PropertyName("OfficialRemarks")
    public void setOfficialRemarks(String officialRemarks) {
        OfficialRemarks = officialRemarks;
    }

    @PropertyName("decidedAt")
    public String getDecidedAt() {
        return decidedAt != null ? decidedAt : "";
    }

    @PropertyName("decidedAt")
    public void setDecidedAt(String decidedAt) {
        this.decidedAt = decidedAt;
    }

    @PropertyName("decidedBy")
    public String getDecidedBy() {
        return decidedBy != null ? decidedBy : "";
    }

    @PropertyName("decidedBy")
    public void setDecidedBy(String decidedBy) {
        this.decidedBy = decidedBy;
    }

    @PropertyName("SubmittedAt")
    public Timestamp getSubmittedAtTimestamp() {
        return SubmittedAt;
    }

    @PropertyName("SubmittedAt")
    public void setSubmittedAtTimestamp(Timestamp submittedAt) {
        SubmittedAt = submittedAt;
    }

    public String getSubmittedAt() {
        if (SubmittedAt != null) {
            SimpleDateFormat dateFormat = new SimpleDateFormat(
                    "MMM dd, yyyy hh:mm a", Locale.getDefault());
            return dateFormat.format(SubmittedAt.toDate());
        }
        return "";
    }

    public boolean isReport() {
        return isReport;
    }

    public void setReport(boolean report) {
        isReport = report;
    }

    public int getComplaintId() {
        return id != null ? id.hashCode() : 0;
    }
}
