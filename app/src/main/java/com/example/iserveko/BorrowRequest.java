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

public class BorrowRequest {
    private static final String TAG = "BorrowRequest";

    @DocumentId
    private String documentId;
    private String resident_email;
    @PropertyName("uid")
    private String residentUid;
    @PropertyName("residentUid")
    private String legacyResidentUid;
    private String resident_name;
    private String mobileNumber;
    private String address;
    private int tables_requested;
    private int chairs_requested;
    private Object borrow_date;
    private String purpose;
    private String status; // "Pending", "Approved", "Declined", "Returned"
    private Object request_date;
    private Object createdAt;
    @PropertyName("officialRemarks")
    private String remarks;
    @PropertyName("remarks")
    private String legacyRemarks;

    public BorrowRequest() {
        // Required for Firestore
    }

    public BorrowRequest(int id, String residentEmail, String residentName, int tablesRequested,
                         int chairsRequested, String borrowDate, String purpose, String status,
                         String requestDate, String remarks) {
        this.documentId = String.valueOf(id);
        this.resident_email = residentEmail != null ? residentEmail : "";
        this.residentUid = "";
        this.resident_name = residentName != null ? residentName : "";
        this.tables_requested = tablesRequested;
        this.chairs_requested = chairsRequested;
        this.borrow_date = borrowDate != null ? borrowDate : "";
        this.purpose = purpose != null ? purpose : "";
        this.status = status != null ? status : "Pending";
        this.request_date = requestDate != null ? requestDate : "";
        this.remarks = remarks != null ? remarks : "";
    }

    public BorrowRequest(String documentId, String residentEmail, String residentUid, String residentName, int tablesRequested,
                         int chairsRequested, Object borrow_date, String purpose, String status,
                         Object request_date, String remarks) {
        this.documentId = documentId;
        this.resident_email = residentEmail != null ? residentEmail : "";
        this.residentUid = residentUid != null ? residentUid : "";
        this.resident_name = residentName != null ? residentName : "";
        this.tables_requested = tablesRequested;
        this.chairs_requested = chairsRequested;
        this.borrow_date = borrow_date;
        this.purpose = purpose != null ? purpose : "";
        this.status = status != null ? status : "Pending";
        this.request_date = request_date;
        this.remarks = remarks != null ? remarks : "";
    }

    public static BorrowRequest fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        try {
            BorrowRequest req = doc.toObject(BorrowRequest.class);
            if (req != null) {
                if (req.getDocumentId() == null || req.getDocumentId().isEmpty()) {
                    req.setDocumentId(doc.getId());
                }
                return req;
            }
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual BorrowRequest parsing for doc " + doc.getId(), e);
        }

        BorrowRequest fallback = new BorrowRequest();
        fallback.setDocumentId(doc.getId());
        fallback.setResidentEmail(asString(doc.get("resident_email")));
        String uid = asString(doc.get("uid"));
        if (uid.isEmpty()) uid = asString(doc.get("residentUid"));
        fallback.setResidentUid(uid);
        fallback.setResidentName(asString(doc.get("resident_name")));
        fallback.setMobileNumber(asString(doc.get("mobileNumber")));
        fallback.setAddress(asString(doc.get("address")));
        fallback.setTablesRequested(parseIntObj(doc.get("tables_requested")));
        fallback.setChairsRequested(parseIntObj(doc.get("chairs_requested")));
        fallback.setBorrowDate(doc.get("borrow_date"));
        fallback.setPurpose(asString(doc.get("purpose")));
        String st = asString(doc.get("status"));
        fallback.setStatus(st.isEmpty() ? "Pending" : st);
        fallback.setRequestDate(doc.get("request_date") != null ? doc.get("request_date") : doc.get("createdAt"));
        fallback.setCreatedAt(doc.get("createdAt"));
        String rem = asString(doc.get("officialRemarks"));
        if (rem.isEmpty()) rem = asString(doc.get("remarks"));
        fallback.setRemarks(rem);
        return fallback;
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    @Exclude
    public int getId() { return documentId != null ? documentId.hashCode() : 0; }

    @PropertyName("resident_email")
    public String getResidentEmail() { return resident_email != null ? resident_email : ""; }
    @PropertyName("resident_email")
    public void setResidentEmail(String resident_email) { this.resident_email = resident_email; }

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

    @PropertyName("resident_name")
    public String getResidentName() { return resident_name != null ? resident_name : ""; }
    @PropertyName("resident_name")
    public void setResidentName(String resident_name) { this.resident_name = resident_name; }

    public String getMobileNumber() { return mobileNumber != null ? mobileNumber : ""; }
    public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

    public String getAddress() { return address != null ? address : ""; }
    public void setAddress(String address) { this.address = address; }

    @PropertyName("tables_requested")
    public int getTablesRequested() { return tables_requested; }
    @PropertyName("tables_requested")
    public void setTablesRequested(int tables_requested) { this.tables_requested = tables_requested; }

    @PropertyName("chairs_requested")
    public int getChairsRequested() { return chairs_requested; }
    @PropertyName("chairs_requested")
    public void setChairsRequested(int chairs_requested) { this.chairs_requested = chairs_requested; }

    @PropertyName("borrow_date")
    public String getBorrowDate() {
        return parseDateObj(borrow_date);
    }
    @PropertyName("borrow_date")
    public void setBorrowDate(Object borrow_date) { this.borrow_date = borrow_date; }

    public String getPurpose() { return purpose != null ? purpose : ""; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getStatus() { return status != null && !status.trim().isEmpty() ? status : "Pending"; }
    public void setStatus(String status) { this.status = status; }

    @PropertyName("request_date")
    public String getRequestDate() {
        return parseDateObj(request_date != null ? request_date : createdAt);
    }
    @PropertyName("request_date")
    public void setRequestDate(Object request_date) { this.request_date = request_date; }

    public Object getCreatedAt() { return createdAt; }
    public void setCreatedAt(Object createdAt) { this.createdAt = createdAt; }

    @Exclude
    public Object getRequestDateObject() { return request_date != null ? request_date : createdAt; }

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

    private static String asString(Object obj) {
        return obj != null ? obj.toString().trim() : "";
    }

    private static int parseIntObj(Object obj) {
        if (obj == null) return 0;
        if (obj instanceof Number) return ((Number) obj).intValue();
        try {
            String s = obj.toString().trim();
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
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
