package com.example.iserveko;

import com.google.firebase.firestore.DocumentId;

public class ResidentUser {
    @DocumentId
    private String documentId;
    private String fullName;
    private String email;
    private String address;
    private String phone;
    private String role;
    private String civilStatus;
    private String birthdate;

    public ResidentUser() {
        // Required for Firestore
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
        this.phone = mobile != null ? mobile : "";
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
        return "Unknown Resident";
    }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email != null ? email : ""; }
    public void setEmail(String email) { this.email = email; }

    public String getAddress() { return address != null ? address : ""; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone != null ? phone : ""; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getMobile() { return getPhone(); }
    public void setMobile(String mobile) { setPhone(mobile); }

    public String getRole() { return role != null ? role : "resident"; }
    public void setRole(String role) { this.role = role; }

    public String getCivilStatus() { return civilStatus != null ? civilStatus : ""; }
    public void setCivilStatus(String civilStatus) { this.civilStatus = civilStatus; }

    public String getBirthdate() { return birthdate != null ? birthdate : ""; }
    public void setBirthdate(String birthdate) { this.birthdate = birthdate; }
}
