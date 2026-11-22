package com.example.iserveko;

public class EmergencyContactEntity {
    private final int contactId;
    private final String name;
    private final String category;
    private final String phone;

    public EmergencyContactEntity(int contactId, String name, String category, String phone) {
        this.contactId = contactId;
        this.name = name;
        this.category = category;
        this.phone = phone;
    }

    public int getContactId() { return contactId; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getPhone() { return phone; }
}
