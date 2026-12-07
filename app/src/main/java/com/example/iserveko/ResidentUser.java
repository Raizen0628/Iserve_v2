package com.example.iserveko;

import android.util.Log;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

public class ResidentUser {
    private static final String TAG = "ResidentUser";

    @DocumentId
    private String documentId;
    private String fullName;
    @PropertyName("first_name")
    private String firstNameFallback;
    private String email;
    private String address;
    @Exclude
    private String addressFallback;
    private String phone;
    @PropertyName("mobileNumber")
    private String mobileNumber;
    @PropertyName("contactNumber")
    private String contactNumber;
    @PropertyName("mobile")
    private String mobile;
    private String role;
    private String civilStatus;
    @PropertyName("civil_status")
    private String civilStatusFallback;
    private String birthdate;
    private String profilePhotoUrl;
    private Object photoUpdatedAt;

    public ResidentUser() {
        // Required for Firestore
    }

    public static ResidentUser fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        ResidentUser user = null;
        try {
            user = doc.toObject(ResidentUser.class);
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual ResidentUser parsing for doc " + doc.getId(), e);
        }
        if (user == null) {
            user = new ResidentUser();
            user.setFullName(UserProfileRepository.extractFullName(doc));
            user.setEmail(asString(doc.get("email")));
            user.setMobileNumber(UserProfileRepository.extractMobileNumber(doc));
            user.setProfilePhotoUrl(asString(doc.get("profilePhotoUrl")));
            String civil = asString(doc.get("civilStatus"));
            if (civil.isEmpty()) civil = asString(doc.get("civil_status"));
            user.setCivilStatus(civil);
            user.setBirthdate(asString(doc.get("birthdate")));
        }
        user.setDocumentId(doc.getId());
        if (user.getAddress().isEmpty()) {
            String fallbackAddress = UserProfileRepository.extractAddress(doc);
            if (!fallbackAddress.isEmpty()) user.setAddress(fallbackAddress);
        }
        String role = asString(doc.get("role"));
        if (role.isEmpty()) role = asString(doc.get("Role"));
        if (!role.isEmpty()) user.setRole(role);
        if (user.getPhotoUpdatedAt() == null) user.setPhotoUpdatedAt(doc.get("photoUpdatedAt"));
        return user;
    }

    private static String asString(Object obj) {
        return obj != null ? obj.toString().trim() : "";
    }

    public ResidentUser(int id, String firstName, String middleName, String lastName, String email, String address, String mobile, String role) {
        this(id, firstName, middleName, lastName, email, address, mobile, role, "", "");
    }

    public ResidentUser(int id, String firstName, String middleName, String lastName, String email, String address, String mobile, String role, String civilStatus, String birthdate) {
        this.documentId = String.valueOf(id);
        StringBuilder sb = new StringBuilder();
        if (firstName != null && !firstName.trim().isEmpty()) sb.append(firstName.trim());
        if (middleName != null && !middleName.trim().isEmpty()) sb.append(" ").append(middleName.trim());
        if (lastName != null && !lastName.trim().isEmpty()) sb.append(" ").append(lastName.trim());
        this.fullName = sb.toString().trim();
        this.email = email != null ? email : "";
        this.address = address != null ? address : "";
        this.mobileNumber = mobile != null ? mobile : "";
        this.phone = this.mobileNumber;
        this.role = role != null ? role : "resident";
        this.civilStatus = civilStatus != null ? civilStatus : "";
        this.birthdate = birthdate != null ? birthdate : "";
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getId() { return documentId != null ? documentId.hashCode() : 0; }

    public String getFullName() {
        if (fullName != null && !fullName.trim().isEmpty()) return fullName.trim();
        if (firstNameFallback != null && !firstNameFallback.trim().isEmpty()) return firstNameFallback.trim();
        return "Unknown Resident";
    }
    public void setFullName(String fullName) { this.fullName = fullName; }

    @PropertyName("first_name")
    public String getFirstNameFallback() { return firstNameFallback; }
    @PropertyName("first_name")
    public void setFirstNameFallback(String firstNameFallback) { this.firstNameFallback = firstNameFallback; }

    public String getEmail() { return email != null ? email.trim() : ""; }
    public void setEmail(String email) { this.email = email; }

    public String getAddress() {
        if (address != null && !address.trim().isEmpty()) return address.trim();
        if (addressFallback != null && !addressFallback.trim().isEmpty()) return addressFallback.trim();
        return "";
    }
    public void setAddress(String address) { this.address = address; }

    @Exclude
    public String getAddressFallback() { return addressFallback; }
    @Exclude
    public void setAddressFallback(String addressFallback) { this.addressFallback = addressFallback; }

    public String getPhone() {
        if (mobileNumber != null && !mobileNumber.trim().isEmpty()) return mobileNumber.trim();
        if (phone != null && !phone.trim().isEmpty()) return phone.trim();
        if (mobile != null && !mobile.trim().isEmpty()) return mobile.trim();
        if (contactNumber != null && !contactNumber.trim().isEmpty()) return contactNumber.trim();
        return "";
    }
    public void setPhone(String phone) { this.phone = phone; }

    @PropertyName("mobileNumber")
    public String getMobileNumber() { return getPhone(); }
    @PropertyName("mobileNumber")
    public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

    @PropertyName("mobile")
    public String getMobile() { return getPhone(); }
    @PropertyName("mobile")
    public void setMobile(String mobile) { this.mobile = mobile; }

    @PropertyName("contactNumber")
    public String getContactNumber() { return getPhone(); }
    @PropertyName("contactNumber")
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }

    public String getRole() { return role != null ? role : "resident"; }
    public void setRole(String role) { this.role = role; }

    public String getCivilStatus() {
        if (civilStatus != null && !civilStatus.trim().isEmpty()) return civilStatus.trim();
        if (civilStatusFallback != null && !civilStatusFallback.trim().isEmpty()) return civilStatusFallback.trim();
        return "";
    }
    public void setCivilStatus(String civilStatus) { this.civilStatus = civilStatus; }

    @PropertyName("civil_status")
    public String getCivilStatusFallback() { return civilStatusFallback; }
    @PropertyName("civil_status")
    public void setCivilStatusFallback(String civilStatusFallback) { this.civilStatusFallback = civilStatusFallback; }

    public String getBirthdate() { return birthdate != null ? birthdate.trim() : ""; }
    public void setBirthdate(String birthdate) { this.birthdate = birthdate; }

    public String getProfilePhotoUrl() { return profilePhotoUrl != null ? profilePhotoUrl.trim() : ""; }
    public void setProfilePhotoUrl(String profilePhotoUrl) { this.profilePhotoUrl = profilePhotoUrl; }

    public Object getPhotoUpdatedAt() { return photoUpdatedAt; }
    public void setPhotoUpdatedAt(Object photoUpdatedAt) { this.photoUpdatedAt = photoUpdatedAt; }
}
