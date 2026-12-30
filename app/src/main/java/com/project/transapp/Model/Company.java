package com.project.transapp.Model;

public class Company {
    private String companyId;
    private String companyName;
    private String ownerName;
    private String contactNumber;
    private String email;
    private String address;
    private String gstin;
    private String createdOn;
    private String userRole; // Role of current user in this company

    public Company() {
        // Firebase default constructor
    }

    public Company(String companyId, String companyName, String ownerName, String contactNumber,
                   String email, String address, String gstin, String createdOn) {
        this.companyId = companyId;
        this.companyName = companyName;
        this.ownerName = ownerName;
        this.contactNumber = contactNumber;
        this.email = email;
        this.address = address;
        this.gstin = gstin;
        this.createdOn = createdOn;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getGstin() {
        return gstin;
    }

    public void setGstin(String gstin) {
        this.gstin = gstin;
    }

    public String getCreatedOn() {
        return createdOn;
    }

    public void setCreatedOn(String createdOn) {
        this.createdOn = createdOn;
    }

    public String getUserRole() {
        return userRole;
    }

    public void setUserRole(String userRole) {
        this.userRole = userRole;
    }
}
