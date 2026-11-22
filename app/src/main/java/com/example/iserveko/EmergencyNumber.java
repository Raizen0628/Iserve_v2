package com.example.iserveko;

import java.io.Serializable;

/**
 * Represents a single dialable phone number associated with an emergency contact agency.
 */
public class EmergencyNumber implements Serializable {
    private final int numberId;
    private final int contactId;
    private final String phone;
    private final String label;

    public EmergencyNumber(int numberId, int contactId, String phone, String label) {
        this.numberId = numberId;
        this.contactId = contactId;
        this.phone = phone != null ? phone : "";
        this.label = label != null ? label : "";
    }

    public int getNumberId() {
        return numberId;
    }

    public int getContactId() {
        return contactId;
    }

    public String getPhone() {
        return phone;
    }

    public String getLabel() {
        return label;
    }
}
