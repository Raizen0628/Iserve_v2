package com.example.iserveko;

import android.util.Log;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.PropertyName;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;

public class RondaRequest implements Serializable {
    private static final String TAG = "RondaRequest";

    @DocumentId
    private String documentId;
    private String reason;
    private String urgency; // "Low", "Medium", "High"
    private String notes;
    private String status; // "Pending", "Dispatched", "On-Site", "Resolved", "Cancelled"
    private String officialRemarks;
    private String decline_reason;
    private String resident_name;
    private String resident_phone;
    private String resident_address;
    private String resident_email;
    private String resident_uid;
    private String assigned_to;
    private String handledBy;
    private String updatedBy;
    private List<String> photoUrls = new ArrayList<>();

    // Location fields
    private double incident_lat;
    private double incident_lng;
    private String incident_address;
    private String landmark;
    private double resident_lat;
    private double resident_lng;
    private Object lastLocationUpdate;

    // Timestamps
    private Object request_date;
    private String request_time;
    private Object createdAt;
    private Object updatedAt;
    private Object patrol_date;
    private String patrol_time;

    public RondaRequest() {
        // Required for Firestore deserialization
    }

    public static RondaRequest fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        RondaRequest r = null;
        try {
            r = doc.toObject(RondaRequest.class);
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual RondaRequest parsing for doc " + doc.getId(), e);
        }
        if (r == null) {
            r = new RondaRequest();
        }
        r.setDocumentId(doc.getId());
        if (r.getReason().isEmpty()) r.setReason(asString(doc.get("reason")));
        String urg = asString(doc.get("urgency"));
        if (!urg.isEmpty()) r.setUrgency(urg);
        if (r.getNotes().isEmpty()) r.setNotes(asString(doc.get("notes")));
        String st = asString(doc.get("status"));
        if (!st.isEmpty()) r.setStatus(st);
        String rem = firstNonEmpty(asString(doc.get("officialRemarks")), asString(doc.get("decline_reason")), asString(doc.get("remarks")));
        if (!rem.isEmpty()) r.setOfficialRemarks(rem);
        String rName = firstNonEmpty(asString(doc.get("residentName")), asString(doc.get("resident_name")));
        if (!rName.isEmpty()) r.setResidentName(rName);
        String rPhone = firstNonEmpty(asString(doc.get("mobileNumber")), asString(doc.get("phone")), asString(doc.get("resident_phone")));
        if (!rPhone.isEmpty()) r.setResidentMobile(rPhone);
        String rAddr = firstNonEmpty(asString(doc.get("address")), asString(doc.get("resident_address")));
        if (!rAddr.isEmpty()) r.setResidentAddress(rAddr);
        if (r.getResidentEmail().isEmpty()) r.setResidentEmail(asString(doc.get("resident_email")));
        String uid = firstNonEmpty(asString(doc.get("uid")), asString(doc.get("resident_uid")));
        if (!uid.isEmpty()) r.setResidentUid(uid);
        if (r.getAssignedPatrolUnitName().isEmpty()) r.setAssignedTo(asString(doc.get("assigned_to")));
        if (r.getIncident_address().isEmpty()) {
            String incAddr = firstNonEmpty(asString(doc.get("incident_address")), asString(doc.get("location")));
            if (!incAddr.isEmpty()) r.setIncident_address(incAddr);
        }
        if (r.getLandmark().isEmpty()) r.setLandmark(asString(doc.get("landmark")));
        r.setIncident_lat(parseDoubleObj(doc.get("incident_lat"), r.getIncident_lat()));
        r.setIncident_lng(parseDoubleObj(doc.get("incident_lng"), r.getIncident_lng()));
        r.setResident_lat(parseDoubleObj(doc.get("resident_lat"), r.getResident_lat()));
        r.setResident_lng(parseDoubleObj(doc.get("resident_lng"), r.getResident_lng()));
        if (r.getCreatedAt() == null) r.setCreatedAt(doc.get("createdAt"));
        if (r.getRequestTimeOnly().isEmpty()) r.setRequestTimeOnly(asString(doc.get("request_time")));
        if (r.getRequestTime().isEmpty()) r.setPatrolTime(asString(doc.get("patrol_time")));
        if (r.getPhotoUrls().isEmpty()) {
            Object rawPhotos = doc.get("photoUrls");
            if (rawPhotos instanceof List) {
                List<String> urls = new ArrayList<>();
                for (Object item : (List<?>) rawPhotos) {
                    if (item != null) urls.add(item.toString());
                }
                r.setPhotoUrls(urls);
            }
        }
        return r;
    }

    private static String asString(Object obj) {
        return obj != null ? obj.toString().trim() : "";
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }

    private static double parseDoubleObj(Object obj, double fallback) {
        if (obj instanceof Number) return ((Number) obj).doubleValue();
        if (obj != null) {
            try {
                return Double.parseDouble(obj.toString().trim());
            } catch (NumberFormatException ignored) {}
        }
        return fallback;
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getRondaId() { return documentId != null ? Math.abs(documentId.hashCode() % 100000) : 0; }

    public List<String> getPhotoUrls() { return photoUrls != null ? photoUrls : new ArrayList<>(); }
    public void setPhotoUrls(List<String> photoUrls) { this.photoUrls = photoUrls; }

    public String getReason() { return reason != null ? reason : ""; }
    public void setReason(String reason) { this.reason = reason; }

    public String getUrgency() { return urgency != null ? urgency : "Medium"; }
    public void setUrgency(String urgency) { this.urgency = urgency; }

    public String getNotes() { return notes != null ? notes : ""; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status != null ? status : "Pending"; }
    public void setStatus(String status) { this.status = status; }

    @PropertyName("officialRemarks")
    public String getOfficialRemarks() {
        return officialRemarks != null && !officialRemarks.isEmpty() ? officialRemarks : (decline_reason != null ? decline_reason : "");
    }
    @PropertyName("officialRemarks")
    public void setOfficialRemarks(String officialRemarks) { this.officialRemarks = officialRemarks; }

    @PropertyName("decline_reason")
    public String getDeclineReason() { return decline_reason != null ? decline_reason : ""; }
    @PropertyName("decline_reason")
    public void setDeclineReason(String decline_reason) { this.decline_reason = decline_reason; }

    @PropertyName("resident_name")
    public String getResidentName() { return resident_name != null ? resident_name : ""; }
    @PropertyName("resident_name")
    public void setResidentName(String resident_name) { this.resident_name = resident_name; }

    @PropertyName("resident_phone")
    public String getResidentMobile() { return resident_phone != null ? resident_phone : ""; }
    @PropertyName("resident_phone")
    public void setResidentMobile(String resident_phone) { this.resident_phone = resident_phone; }

    @PropertyName("resident_address")
    public String getResidentAddress() { return resident_address != null ? resident_address : ""; }
    @PropertyName("resident_address")
    public void setResidentAddress(String resident_address) { this.resident_address = resident_address; }

    @PropertyName("resident_email")
    public String getResidentEmail() { return resident_email != null ? resident_email : ""; }
    @PropertyName("resident_email")
    public void setResidentEmail(String resident_email) { this.resident_email = resident_email; }

    @PropertyName("uid")
    public String getResidentUid() { return resident_uid != null ? resident_uid : ""; }
    @PropertyName("uid")
    public void setResidentUid(String resident_uid) { this.resident_uid = resident_uid; }

    @PropertyName("assigned_to")
    public String getAssignedPatrolUnitName() { return assigned_to != null ? assigned_to : ""; }
    @PropertyName("assigned_to")
    public void setAssignedTo(String assigned_to) { this.assigned_to = assigned_to; }

    public String getHandledBy() { return handledBy != null ? handledBy : ""; }
    public void setHandledBy(String handledBy) { this.handledBy = handledBy; }

    @PropertyName("updatedBy")
    public String getUpdatedBy() { return updatedBy != null ? updatedBy : ""; }
    @PropertyName("updatedBy")
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }

    // Coordinates and Address
    public double getIncident_lat() { return incident_lat; }
    public void setIncident_lat(double incident_lat) { this.incident_lat = incident_lat; }

    public double getIncident_lng() { return incident_lng; }
    public void setIncident_lng(double incident_lng) { this.incident_lng = incident_lng; }

    public String getIncident_address() { return incident_address != null ? incident_address : ""; }
    public void setIncident_address(String incident_address) { this.incident_address = incident_address; }

    public String getLandmark() { return landmark != null ? landmark : ""; }
    public void setLandmark(String landmark) { this.landmark = landmark; }

    public double getResident_lat() { return resident_lat; }
    public void setResident_lat(double resident_lat) { this.resident_lat = resident_lat; }

    public double getResident_lng() { return resident_lng; }
    public void setResident_lng(double resident_lng) { this.resident_lng = resident_lng; }

    public Object getLastLocationUpdate() { return lastLocationUpdate; }
    public void setLastLocationUpdate(Object lastLocationUpdate) { this.lastLocationUpdate = lastLocationUpdate; }

    public String getLocation() {
        if (incident_address != null && !incident_address.isEmpty()) return incident_address;
        if (landmark != null && !landmark.isEmpty()) return landmark;
        return "";
    }

    public double getLatitude() { return incident_lat != 0 ? incident_lat : resident_lat; }
    public double getLongitude() { return incident_lng != 0 ? incident_lng : resident_lng; }

    // Legacy date / time support
    @PropertyName("patrol_date")
    public String getRequestDate() {
        return parseDateObj(patrol_date != null ? patrol_date : (createdAt != null ? createdAt : request_date));
    }
    @PropertyName("patrol_date")
    public void setPatrolDate(Object patrol_date) { this.patrol_date = patrol_date; }

    @PropertyName("request_date")
    public void setRequestDate(Object request_date) { this.request_date = request_date; }

    public Object getRequestDateObject() {
        return createdAt != null ? createdAt : (request_date != null ? request_date : patrol_date);
    }

    @PropertyName("request_time")
    public String getRequestTimeOnly() { return request_time != null ? request_time : ""; }
    @PropertyName("request_time")
    public void setRequestTimeOnly(String request_time) { this.request_time = request_time; }

    @PropertyName("patrol_time")
    public String getRequestTime() { return patrol_time != null ? patrol_time : ""; }
    @PropertyName("patrol_time")
    public void setPatrolTime(String patrol_time) { this.patrol_time = patrol_time; }

    public Object getCreatedAt() { return createdAt; }
    public void setCreatedAt(Object createdAt) { this.createdAt = createdAt; }

    public Object getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Object updatedAt) { this.updatedAt = updatedAt; }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        return obj.toString();
    }
}
