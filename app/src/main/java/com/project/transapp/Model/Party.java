package com.project.transapp.Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Party {
    private String key;
    private String createdOn;
    private String pageNumber;
    private List<String> pageNumbers;
    private String partyName;
    private String remark;

    // Empty constructor for Firebase
    public Party() {
    }

    // Constructor
    public Party(String key, String createdOn, String pageNumber, String partyName, String remark) {
        this.key = key;
        this.createdOn = createdOn;
        this.pageNumber = pageNumber;
        this.pageNumbers = new ArrayList<>();
        if (pageNumber != null) {
            for (String number : Arrays.asList(pageNumber.split(","))) {
                String trimmed = number.trim();
                if (!trimmed.isEmpty()) this.pageNumbers.add(trimmed);
            }
        }
        this.partyName = partyName;
        this.remark = remark;
    }

    // Getters and Setters
    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getCreatedOn() {
        return createdOn;
    }

    public void setCreatedOn(String createdOn) {
        this.createdOn = createdOn;
    }

    public String getPageNumber() {
        return pageNumber;
    }

    public void setPageNumber(String pageNumber) {
        this.pageNumber = pageNumber;
    }

    public List<String> getPageNumbers() {
        return pageNumbers;
    }

    public void setPageNumbers(List<String> pageNumbers) {
        this.pageNumbers = pageNumbers;
    }

    public List<String> getDisplayPageNumbers() {
        List<String> numbers = new ArrayList<>();
        if (pageNumbers != null) {
            for (String number : pageNumbers) {
                if (number != null && !number.trim().isEmpty()) {
                    numbers.add(number.trim());
                }
            }
        }

        if (pageNumber != null) {
            for (String number : Arrays.asList(pageNumber.split(","))) {
                String trimmed = number.trim();
                if (!trimmed.isEmpty() && !numbers.contains(trimmed)) {
                    numbers.add(trimmed);
                }
            }
        }
        return numbers;
    }

    public String getDisplayPageNumbersText() {
        return String.join(", ", getDisplayPageNumbers());
    }

    public String getPartyName() {
        return partyName;
    }

    public void setPartyName(String partyName) {
        this.partyName = partyName;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
