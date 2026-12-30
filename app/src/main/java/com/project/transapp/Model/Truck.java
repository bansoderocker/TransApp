package com.project.transapp.Model;
public class Truck {
    private String key;
    private String TruckNumber;
    private String remark;
    private boolean selfOwned; // true = Self Owned, false = Other Owner
    private String createdBy;
    private String modifiedBy;


    // Required empty constructor for Firebase
    public Truck() {
    }

    public Truck(String key, String truckNumber, String remark,boolean selfOwned) {
        this.key = key;
        this.TruckNumber = truckNumber;
        this.remark = remark;
        this.selfOwned = selfOwned;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public String getTruckNumber() {
        if (TruckNumber != null) return TruckNumber;
        if (truckNumber != null) return truckNumber;
        return name;
    }

    public void setTruckNumber(String truckNumber) {
        this.TruckNumber = truckNumber;
        this.truckNumber = truckNumber;
    }

    // Web master compatible field (lower camel case).
    private String truckNumber;
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    private String name;

    public boolean isSelfOwned() {
        return selfOwned;
    }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String value) { createdBy = value; }
    public String getModifiedBy() { return modifiedBy; }
    public void setModifiedBy(String value) { modifiedBy = value; }

    public void setSelfOwned(boolean selfOwned) {
        this.selfOwned = selfOwned;
    }
}
