package com.example.iserveko;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.PropertyName;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class BorrowRequest {
    @DocumentId
    private String documentId;
    private String resident_email;
    private String residentUid;
    private String resident_name;
    private int tables_requested;
    private int chairs_requested;
    private Object borrow_date;
    private String purpose;
    private String status; // "Pending", "Approved", "Declined", "Returned"
    private Object request_date;
    private String remarks;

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

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getId() { return documentId != null ? documentId.hashCode() : 0; }

    @PropertyName("resident_email")
    public String getResidentEmail() { return resident_email; }
    @PropertyName("resident_email")
    public void setResidentEmail(String resident_email) { this.resident_email = resident_email; }

    public String getResidentUid() { return residentUid; }
    public void setResidentUid(String residentUid) { this.residentUid = residentUid; }

    @PropertyName("resident_name")
    public String getResidentName() { return resident_name; }
    @PropertyName("resident_name")
    public void setResidentName(String resident_name) { this.resident_name = resident_name; }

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

    public String getStatus() { return status != null ? status : "Pending"; }
    public void setStatus(String status) { this.status = status; }

    @PropertyName("request_date")
    public String getRequestDate() {
        return parseDateObj(request_date);
    }
    @PropertyName("request_date")
    public void setRequestDate(Object request_date) { this.request_date = request_date; }

    public Object getRequestDateObject() { return request_date; }

    public String getRemarks() { return remarks != null ? remarks : ""; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        return obj.toString();
    }
}
