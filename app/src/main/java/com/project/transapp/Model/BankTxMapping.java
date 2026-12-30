package com.project.transapp.Model;

public class BankTxMapping {
    private String transactionKey;
    private String partyId;
    private String partyName;
    private String proprietorId;
    private String proprietorName;
    private String paymentDate;
    private double paymentAmount;
    private String transactionRef;
    private String mappedSmsId;
    private String smsBody;
    private String remark;

    public BankTxMapping() {
    }

    public BankTxMapping(String transactionKey, String partyId, String partyName, String proprietorId,
                         String proprietorName, String paymentDate, double paymentAmount,
                         String transactionRef, String mappedSmsId, String smsBody) {
        this(transactionKey, partyId, partyName, proprietorId, proprietorName, paymentDate,
                paymentAmount, transactionRef, mappedSmsId, smsBody, "");
    }

    public BankTxMapping(String transactionKey, String partyId, String partyName, String proprietorId,
                         String proprietorName, String paymentDate, double paymentAmount,
                         String transactionRef, String mappedSmsId, String smsBody, String remark) {
        this.transactionKey = transactionKey;
        this.partyId = partyId;
        this.partyName = partyName;
        this.proprietorId = proprietorId;
        this.proprietorName = proprietorName;
        this.paymentDate = paymentDate;
        this.paymentAmount = paymentAmount;
        this.transactionRef = transactionRef;
        this.mappedSmsId = mappedSmsId;
        this.smsBody = smsBody;
        this.remark = remark;
    }

    public String getTransactionKey() {
        return transactionKey;
    }

    public String getPartyId() {
        return partyId;
    }

    public String getPartyName() {
        return partyName != null ? partyName : "Party";
    }

    public String getProprietorId() {
        return proprietorId;
    }

    public String getProprietorName() {
        return proprietorName;
    }

    public String getProprietorShortName() {
        if (proprietorName == null || proprietorName.trim().isEmpty()) return "MAPPED";
        StringBuilder initials = new StringBuilder();
        for (String word : proprietorName.trim().split("\\s+")) {
            if (!word.isEmpty()) initials.append(Character.toUpperCase(word.charAt(0)));
        }
        return initials.length() == 0 ? "MAPPED" : initials.toString();
    }

    public String getPaymentDate() {
        return paymentDate;
    }

    public double getPaymentAmount() {
        return paymentAmount;
    }

    public String getTransactionRef() {
        return transactionRef;
    }

    public String getMappedSmsId() {
        return mappedSmsId;
    }

    public String getSmsBody() {
        return smsBody;
    }

    public String getRemark() {
        return remark != null ? remark : "";
    }
}
