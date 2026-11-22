package com.example.iserveko;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One agency and all of its dialable numbers.
 */
public final class EmergencyContact implements Serializable {
    public final int id;
    public final String name;
    public final String category;
    public final List<String> numbers;
    public final List<EmergencyNumber> detailedNumbers;
    public final int sortOrder;
    public final boolean isActive;

    public EmergencyContact(String name, String category, String... numbers) {
        this(-1, name, category, Arrays.asList(numbers), 0, true);
    }

    public EmergencyContact(int id, String name, String category, List<String> numbers) {
        this(id, name, category, numbers, 0, true);
    }

    public EmergencyContact(int id, String name, String category, List<String> numbers, int sortOrder, boolean isActive) {
        this(id, name, category, sortOrder, isActive, toDetailed(id, numbers));
    }

    public EmergencyContact(int id, String name, String category, int sortOrder, boolean isActive,
                            List<EmergencyNumber> detailedNumbers) {
        this.id = id;
        this.name = name != null ? name : "";
        this.category = category != null ? category : "";
        List<EmergencyNumber> dList = detailedNumbers != null ? new ArrayList<>(detailedNumbers) : new ArrayList<>();
        this.detailedNumbers = Collections.unmodifiableList(dList);

        List<String> nList = new ArrayList<>();
        for (EmergencyNumber num : dList) {
            if (num != null && num.getPhone() != null && !num.getPhone().trim().isEmpty()) {
                nList.add(num.getPhone().trim());
            }
        }
        this.numbers = Collections.unmodifiableList(nList);
        this.sortOrder = sortOrder;
        this.isActive = isActive;
    }

    private static List<EmergencyNumber> toDetailed(int id, List<String> numbers) {
        List<EmergencyNumber> list = new ArrayList<>();
        if (numbers != null) {
            for (String n : numbers) {
                if (n != null && !n.trim().isEmpty()) {
                    list.add(new EmergencyNumber(-1, id, n.trim(), ""));
                }
            }
        }
        return list;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public List<String> getNumbers() {
        return numbers;
    }

    public List<EmergencyNumber> getDetailedNumbers() {
        return detailedNumbers;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return isActive;
    }
}
