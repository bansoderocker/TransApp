package com.project.transapp.Model;

public class Driver {
    private String key;
    private String driverName;
    private String licenseNumber;
    private String contactNumber;
    private String createdOn;
    private String createdBy;
    private String modifiedBy;

    public Driver() {
        // Default constructor for Firebase
    }

    public Driver(String key, String driverName, String licenseNumber, String contactNumber, String createdOn) {
        this.key = key;
        this.driverName = driverName;
        this.licenseNumber = licenseNumber;
        this.contactNumber = contactNumber;
        this.createdOn = createdOn;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getDriverName() {
        return driverName;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public String getCreatedOn() {
        return createdOn;
    }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String value) { createdBy = value; }
    public String getModifiedBy() { return modifiedBy; }
    public void setModifiedBy(String value) { modifiedBy = value; }
}
