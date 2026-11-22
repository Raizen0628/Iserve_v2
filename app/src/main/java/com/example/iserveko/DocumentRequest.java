package com.example.iserveko;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class DocumentRequest {
    @DocumentId
    private String documentId;
    private String residentEmail;
    private String residentUid;
    private String fullName;
    private String documentType;
    private String address;
    private String contactNumber;
    private String purpose;
    private String specificDetails;
    private String status; // "Pending", "Approved", "Declined", "Ready for Pickup"
    private Object requestDate;
    private String remarks;
    private String civilStatus;

    public DocumentRequest() {
        // Required for Firestore automatic deserialization
    }

    public DocumentRequest(int id, String residentEmail, String fullName, String documentType,
                           String address, String contactNumber, String purpose,
                           String specificDetails, String status, String requestDate, String remarks) {
        this.documentId = String.valueOf(id);
        this.residentEmail = residentEmail;
        this.fullName = fullName;
        this.documentType = documentType;
        this.address = address;
        this.contactNumber = contactNumber;
        this.purpose = purpose;
        this.specificDetails = specificDetails;
        this.status = status != null ? status : "Pending";
        this.requestDate = requestDate != null ? requestDate : "";
        this.remarks = remarks != null ? remarks : "";
        this.civilStatus = "";
    }

    public DocumentRequest(String documentId, String residentEmail, String residentUid, String fullName, String documentType,
                           String address, String contactNumber, String purpose,
                           String specificDetails, String status, Object requestDate, String remarks, String civilStatus) {
        this.documentId = documentId;
        this.residentEmail = residentEmail != null ? residentEmail : "";
        this.residentUid = residentUid != null ? residentUid : "";
        this.fullName = fullName != null ? fullName : "";
        this.documentType = documentType != null ? documentType : "";
        this.address = address != null ? address : "";
        this.contactNumber = contactNumber != null ? contactNumber : "";
        this.purpose = purpose != null ? purpose : "";
        this.specificDetails = specificDetails != null ? specificDetails : "";
        this.status = status != null ? status : "Pending";
        this.requestDate = requestDate;
        this.remarks = remarks != null ? remarks : "";
        this.civilStatus = civilStatus != null ? civilStatus : "";
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public String getResidentEmail() { return residentEmail; }
    public void setResidentEmail(String residentEmail) { this.residentEmail = residentEmail; }

    public String getResidentUid() { return residentUid; }
    public void setResidentUid(String residentUid) { this.residentUid = residentUid; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getContactNumber() { return contactNumber; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getSpecificDetails() { return specificDetails; }
    public void setSpecificDetails(String specificDetails) { this.specificDetails = specificDetails; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRequestDate() {
        return parseDateObj(requestDate);
    }
    public void setRequestDate(Object requestDate) { this.requestDate = requestDate; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getCivilStatus() { return civilStatus; }
    public void setCivilStatus(String civilStatus) { this.civilStatus = civilStatus; }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        return obj.toString();
    }
}
