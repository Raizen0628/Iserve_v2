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

public class DocumentRequest {
    private static final String TAG = "DocumentRequest";

    @DocumentId
    private String documentId;
    private String residentEmail;
    @PropertyName("uid")
    private String residentUid;
    @PropertyName("residentUid")
    private String legacyResidentUid;
    private String fullName;
    private String documentType;
    private String address;
    @PropertyName("mobileNumber")
    private String mobileNumber;
    private String contactNumber;
    private String phone;
    private String mobile;
    private String purpose;
    private String specificDetails;
    private String status; // "Pending", "Approved", "Declined", "Ready for Pickup"
    private Object requestDate;
    private Object createdAt;
    @PropertyName("officialRemarks")
    private String remarks;
    @PropertyName("remarks")
    private String legacyRemarks;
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
        this.mobileNumber = contactNumber;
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
        this.mobileNumber = contactNumber != null ? contactNumber : "";
        this.contactNumber = this.mobileNumber;
        this.purpose = purpose != null ? purpose : "";
        this.specificDetails = specificDetails != null ? specificDetails : "";
        this.status = status != null ? status : "Pending";
        this.requestDate = requestDate;
        this.remarks = remarks != null ? remarks : "";
        this.civilStatus = civilStatus != null ? civilStatus : "";
    }

    public static DocumentRequest fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        try {
            DocumentRequest req = doc.toObject(DocumentRequest.class);
            if (req != null) {
                if (req.getDocumentId() == null || req.getDocumentId().isEmpty()) {
                    req.setDocumentId(doc.getId());
                }
                return req;
            }
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual DocumentRequest parsing for doc " + doc.getId(), e);
        }

        DocumentRequest fallback = new DocumentRequest();
        fallback.setDocumentId(doc.getId());
        fallback.setResidentEmail(asString(doc.get("residentEmail")));
        String uid = asString(doc.get("uid"));
        if (uid.isEmpty()) uid = asString(doc.get("residentUid"));
        fallback.setResidentUid(uid);
        fallback.setFullName(asString(doc.get("fullName")));
        fallback.setDocumentType(asString(doc.get("documentType")));
        fallback.setAddress(asString(doc.get("address")));
        String mob = asString(doc.get("mobileNumber"));
        if (mob.isEmpty()) mob = asString(doc.get("contactNumber"));
        if (mob.isEmpty()) mob = asString(doc.get("phone"));
        if (mob.isEmpty()) mob = asString(doc.get("mobile"));
        fallback.setMobileNumber(mob);
        fallback.setPurpose(asString(doc.get("purpose")));
        fallback.setSpecificDetails(asString(doc.get("specificDetails")));
        String st = asString(doc.get("status"));
        fallback.setStatus(st.isEmpty() ? "Pending" : st);
        fallback.setRequestDate(doc.get("requestDate"));
        fallback.setCreatedAt(doc.get("createdAt"));
        String rem = asString(doc.get("officialRemarks"));
        if (rem.isEmpty()) rem = asString(doc.get("remarks"));
        fallback.setRemarks(rem);
        fallback.setCivilStatus(asString(doc.get("civilStatus")));
        return fallback;
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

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

    public String getFullName() { return fullName != null ? fullName : ""; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getDocumentType() { return documentType != null ? documentType : ""; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }

    public String getAddress() { return address != null ? address.trim() : ""; }
    public void setAddress(String address) { this.address = address; }

    @PropertyName("mobileNumber")
    public String getMobileNumber() {
        if (mobileNumber != null && !mobileNumber.trim().isEmpty()) return mobileNumber.trim();
        if (contactNumber != null && !contactNumber.trim().isEmpty()) return contactNumber.trim();
        if (phone != null && !phone.trim().isEmpty()) return phone.trim();
        if (mobile != null && !mobile.trim().isEmpty()) return mobile.trim();
        return "";
    }
    @PropertyName("mobileNumber")
    public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

    public String getContactNumber() { return getMobileNumber(); }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getPurpose() { return purpose != null ? purpose : ""; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getSpecificDetails() { return specificDetails != null ? specificDetails : ""; }
    public void setSpecificDetails(String specificDetails) { this.specificDetails = specificDetails; }

    public String getStatus() { return status != null && !status.trim().isEmpty() ? status : "Pending"; }
    public void setStatus(String status) { this.status = status; }

    public String getRequestDate() {
        return parseDateObj(requestDate != null ? requestDate : createdAt);
    }
    public void setRequestDate(Object requestDate) { this.requestDate = requestDate; }

    public Object getCreatedAt() { return createdAt; }
    public void setCreatedAt(Object createdAt) { this.createdAt = createdAt; }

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

    public String getCivilStatus() { return civilStatus != null ? civilStatus : ""; }
    public void setCivilStatus(String civilStatus) { this.civilStatus = civilStatus; }

    private static String asString(Object obj) {
        return obj != null ? obj.toString().trim() : "";
    }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        if (obj instanceof Date) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format((Date) obj);
        }
        return obj.toString();
    }
}
