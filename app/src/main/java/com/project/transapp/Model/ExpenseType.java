package com.project.transapp.Model;

public class ExpenseType {
    private String Key;
    private String Text;
    private String Type; // Added 'type' (Credit/Debit)

    private String CreatedOn;
    private String key;
    private String text;
    private String type;
    private String createdOn;
    private String createdBy;
    private String modifiedBy;

    public ExpenseType() {
        // Default constructor for Firebase
    }

    public ExpenseType(String key, String text,String type,String createdOn) {
        this.Key = key;
        this.Text = text;
        this.Type = type;
        this.CreatedOn = createdOn;
    }

    public String getKey() {
        return Key != null ? Key : key;
    }

    public void setKey(String key) {
        this.Key = key;
        this.key = key;
    }

    public String getText() {
        return Text != null ? Text : text;
    }

    public void setText(String text) {
        this.Text = text;
        this.text = text;
    }

    public String getType() {
        return Type != null ? Type : type;
    }

    public void setType(String type) {
        this.Type = type;
        this.type = type;
    }

    public String getCreatedOn() {
        return CreatedOn != null ? CreatedOn : createdOn;
    }

    public void setCreatedOn(String createdOn) {
        this.CreatedOn = createdOn;
        this.createdOn = createdOn;
    }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String value) { createdBy = value; }
    public String getModifiedBy() { return modifiedBy; }
    public void setModifiedBy(String value) { modifiedBy = value; }
}
