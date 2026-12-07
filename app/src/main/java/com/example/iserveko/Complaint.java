package com.example.iserveko;

import android.util.Log;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;

/**
 * Data model for resident complaints, reports, and feedback stored in Firestore.
 */
public class Complaint implements Serializable {
    private static final String TAG = "Complaint";

    @DocumentId
    private String id;
    private String Category;
    private String Subcategory;
    private String Subject;
    private String Description;
    private String Location;
    private String Landmark;
    private String Address;
    private double incident_lat;
    private double incident_lng;
    private boolean hideIdentity;

    private String Status; // Submitted, Under Review, Scheduled, Closed
    private String ResidentEmail;
    private String ResidentName;
    private String ResidentUid;
    private String ResidentPhone;
    private String ResidentAddress;
    private String OfficialRemarks;
    private List<String> photoUrls = new ArrayList<>();
    private String decidedAt;
    private String decidedBy;
    private Timestamp SubmittedAt;
    private Object createdAt;
    private Object updatedAt;
    private boolean isReport;

    public Complaint() {
        // Required for Firestore deserialization
    }

    public static Complaint fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        Complaint c = null;
        try {
            c = doc.toObject(Complaint.class);
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual Complaint parsing for doc " + doc.getId(), e);
        }
        if (c == null) {
            c = new Complaint();
        }
        c.setId(doc.getId());
        if (c.getCategory().isEmpty()) c.setCategory(asString(doc.get("Category")));
        if (c.getSubject().isEmpty()) c.setSubject(asString(doc.get("Subject")));
        if (c.getDescription().isEmpty()) c.setDescription(asString(doc.get("Description")));
        if (c.getLocation().isEmpty()) {
            String loc = asString(doc.get("Location"));
            if (!loc.isEmpty()) c.setLocation(loc);
        }
        String st = firstNonEmpty(asString(doc.get("status")), asString(doc.get("Status")));
        if (!st.isEmpty()) c.setStatus(st);
        String rem = firstNonEmpty(asString(doc.get("officialRemarks")), asString(doc.get("OfficialRemarks")));
        if (!rem.isEmpty()) c.setOfficialRemarks(rem);
        String email = firstNonEmpty(asString(doc.get("residentEmail")), asString(doc.get("ResidentEmail")));
        if (!email.isEmpty()) c.setResidentEmail(email);
        String name = firstNonEmpty(asString(doc.get("residentName")), asString(doc.get("ResidentName")));
        if (!name.isEmpty()) c.setResidentName(name);
        String uid = firstNonEmpty(asString(doc.get("uid")), asString(doc.get("ResidentUid")));
        if (!uid.isEmpty()) c.setResidentUid(uid);
        String phone = firstNonEmpty(asString(doc.get("residentPhone")), asString(doc.get("ResidentPhone")), asString(doc.get("mobileNumber")));
        if (!phone.isEmpty()) c.setResidentPhone(phone);
        String addr = firstNonEmpty(asString(doc.get("residentAddress")), asString(doc.get("ResidentAddress")), asString(doc.get("address")));
        if (!addr.isEmpty()) c.setResidentAddress(addr);
        if (c.getCreatedAt() == null) c.setCreatedAt(doc.get("createdAt"));
        if (c.getSubmittedAtTimestamp() == null && doc.get("SubmittedAt") instanceof Timestamp) {
            c.setSubmittedAtTimestamp((Timestamp) doc.get("SubmittedAt"));
        }
        if (c.getPhotoUrls().isEmpty()) {
            Object rawPhotos = doc.get("photoUrls");
            if (rawPhotos instanceof List) {
                List<String> urls = new ArrayList<>();
                for (Object item : (List<?>) rawPhotos) {
                    if (item != null) urls.add(item.toString());
                }
                c.setPhotoUrls(urls);
            }
        }
        c.setIncident_lat(parseDoubleObj(doc.get("incident_lat"), c.getIncident_lat()));
        c.setIncident_lng(parseDoubleObj(doc.get("incident_lng"), c.getIncident_lng()));
        return c;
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

    @PropertyName("Subcategory")
    public String getSubcategory() {
        return Subcategory != null ? Subcategory : "";
    }

    @PropertyName("Subcategory")
    public void setSubcategory(String subcategory) {
        Subcategory = subcategory;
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
        if (Location != null && !Location.isEmpty()) return Location;
        if (Landmark != null && !Landmark.isEmpty()) return Landmark;
        if (Address != null && !Address.isEmpty()) return Address;
        return "";
    }

    @PropertyName("Location")
    public void setLocation(String location) {
        Location = location;
    }

    @PropertyName("Landmark")
    public String getLandmark() {
        return Landmark != null ? Landmark : "";
    }

    @PropertyName("Landmark")
    public void setLandmark(String landmark) {
        Landmark = landmark;
    }

    @PropertyName("Address")
    public String getAddress() {
        return Address != null ? Address : "";
    }

    @PropertyName("Address")
    public void setAddress(String address) {
        Address = address;
    }

    @PropertyName("incident_lat")
    public double getIncident_lat() {
        return incident_lat;
    }

    @PropertyName("incident_lat")
    public void setIncident_lat(double incident_lat) {
        this.incident_lat = incident_lat;
    }

    @PropertyName("incident_lng")
    public double getIncident_lng() {
        return incident_lng;
    }

    @PropertyName("incident_lng")
    public void setIncident_lng(double incident_lng) {
        this.incident_lng = incident_lng;
    }

    @PropertyName("hideIdentity")
    public boolean isHideIdentity() {
        return hideIdentity;
    }

    @PropertyName("hideIdentity")
    public void setHideIdentity(boolean hideIdentity) {
        this.hideIdentity = hideIdentity;
    }

    @PropertyName("status")
    public String getStatus() {
        return Status != null ? Status : "Submitted";
    }

    @PropertyName("status")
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

    @PropertyName("uid")
    public String getResidentUid() {
        return ResidentUid != null ? ResidentUid : "";
    }

    @PropertyName("uid")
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

    public List<String> getPhotoUrls() { return photoUrls != null ? photoUrls : new ArrayList<>(); }
    public void setPhotoUrls(List<String> photoUrls) { this.photoUrls = photoUrls; }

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

    @PropertyName("updatedBy")
    public String getDecidedBy() {
        return decidedBy != null ? decidedBy : "";
    }

    @PropertyName("updatedBy")
    public void setDecidedBy(String decidedBy) {
        this.decidedBy = decidedBy;
    }

    @PropertyName("SubmittedAt")
    public Timestamp getSubmittedAtTimestamp() {
        if (SubmittedAt != null) return SubmittedAt;
        if (createdAt instanceof Timestamp) return (Timestamp) createdAt;
        return null;
    }

    @PropertyName("SubmittedAt")
    public void setSubmittedAtTimestamp(Timestamp submittedAt) {
        SubmittedAt = submittedAt;
    }

    public Object getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Object createdAt) {
        this.createdAt = createdAt;
    }

    public Object getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Object updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Exclude
    public String getSubmittedAt() {
        Timestamp ts = getSubmittedAtTimestamp();
        if (ts != null) {
            SimpleDateFormat dateFormat = new SimpleDateFormat(
                    "MMM dd, yyyy hh:mm a", Locale.getDefault());
            return dateFormat.format(ts.toDate());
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
        return id != null ? Math.abs(id.hashCode() % 100000) : 0;
    }
}
