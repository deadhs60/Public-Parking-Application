package com.parkingapp.model;

import java.time.Instant;

public class ParkingRecord {
    private final String recordId;
    private final String lotId;
    private final String lotName;
    private final String slotId;
    private final VehicleType vehicleType;
    private final String vehicleOrUserId;
    private final String entryType;
    private final Instant heldAt;
    private Instant checkInAt;
    private Instant checkOutAt;
    private double amountPaid;
    private PaymentMode paymentMode;
    private String paymentRefMasked;
    private String status;

    public ParkingRecord(String recordId, String lotId, String lotName, String slotId,
                         VehicleType vehicleType, String vehicleOrUserId, String entryType, Instant heldAt) {
        this.recordId = recordId;
        this.lotId = lotId;
        this.lotName = lotName;
        this.slotId = slotId;
        this.vehicleType = vehicleType;
        this.vehicleOrUserId = vehicleOrUserId;
        this.entryType = entryType;
        this.heldAt = heldAt;
        this.status = "HELD";
    }

    public String getRecordId() { return recordId; }
    public String getLotId() { return lotId; }
    public String getLotName() { return lotName; }
    public String getSlotId() { return slotId; }
    public VehicleType getVehicleType() { return vehicleType; }
    public String getVehicleOrUserId() { return vehicleOrUserId; }
    public String getEntryType() { return entryType; }
    public Instant getHeldAt() { return heldAt; }
    public Instant getCheckInAt() { return checkInAt; }
    public void setCheckInAt(Instant checkInAt) { this.checkInAt = checkInAt; }
    public Instant getCheckOutAt() { return checkOutAt; }
    public void setCheckOutAt(Instant checkOutAt) { this.checkOutAt = checkOutAt; }
    public double getAmountPaid() { return amountPaid; }
    public void setAmountPaid(double amountPaid) { this.amountPaid = amountPaid; }
    public PaymentMode getPaymentMode() { return paymentMode; }
    public void setPaymentMode(PaymentMode paymentMode) { this.paymentMode = paymentMode; }
    public String getPaymentRefMasked() { return paymentRefMasked; }
    public void setPaymentRefMasked(String paymentRefMasked) { this.paymentRefMasked = paymentRefMasked; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}