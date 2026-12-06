package com.parkingapp.model;

import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

public class ParkingSlot {
    private final String slotId;
    private final VehicleType vehicleType;
    private SlotStatus status = SlotStatus.AVAILABLE;
    private String assignedUserId;
    private Instant heldAt;
    private Instant holdExpiresAt;
    private Instant checkInAt;
    private final ReentrantLock lock = new ReentrantLock();

    public ParkingSlot(String slotId, VehicleType vehicleType) {
        this.slotId = slotId;
        this.vehicleType = vehicleType;
    }

    public boolean tryHold(String userId, long holdSeconds) {
        lock.lock();
        try {
            if (status == SlotStatus.AVAILABLE) {
                Instant now = Instant.now();
                this.status = SlotStatus.HELD;
                this.assignedUserId = userId;
                this.heldAt = now;
                this.holdExpiresAt = now.plusSeconds(holdSeconds);
                this.checkInAt = null;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean checkIn(String userId) {
        lock.lock();
        try {
            if (status == SlotStatus.HELD) {
                if (assignedUserId != null && !assignedUserId.equalsIgnoreCase(userId)) {
                    return false;
                }
                this.status = SlotStatus.OCCUPIED;
                this.checkInAt = Instant.now();
                this.holdExpiresAt = null;
                return true;
            }
            if (status == SlotStatus.AVAILABLE) {
                this.status = SlotStatus.OCCUPIED;
                this.assignedUserId = userId;
                this.heldAt = null;
                this.checkInAt = Instant.now();
                this.holdExpiresAt = null;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean checkOut() {
        lock.lock();
        try {
            if (status == SlotStatus.OCCUPIED || status == SlotStatus.HELD) {
                this.status = SlotStatus.AVAILABLE;
                this.assignedUserId = null;
                this.heldAt = null;
                this.holdExpiresAt = null;
                this.checkInAt = null;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean expireHoldIfNeeded() {
        lock.lock();
        try {
            if (status == SlotStatus.HELD && holdExpiresAt != null && Instant.now().isAfter(holdExpiresAt)) {
                this.status = SlotStatus.AVAILABLE;
                this.assignedUserId = null;
                this.heldAt = null;
                this.holdExpiresAt = null;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    public String getSlotId() { return slotId; }
    public VehicleType getVehicleType() { return vehicleType; }
    public SlotStatus getStatus() { return status; }
    public String getAssignedUserId() { return assignedUserId; }
    public Instant getHeldAt() { return heldAt; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    public Instant getCheckInAt() { return checkInAt; }
}