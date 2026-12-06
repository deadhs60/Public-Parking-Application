package com.parkingapp.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ParkingLot {
    private final String id;
    private final String name;
    private final String category;
    private final double latitude;
    private final double longitude;
    private final List<ParkingSlot> slots = new ArrayList<>();

    public ParkingLot(String id, String name, String category, double latitude, double longitude) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public void addSlot(ParkingSlot slot) {
        slots.add(slot);
    }

    public List<ParkingSlot> getSlots() {
        return Collections.unmodifiableList(slots);
    }

    public int getAvailableCount(VehicleType type) {
        int count = 0;
        for (ParkingSlot s : slots) {
            s.expireHoldIfNeeded();
            if (s.getVehicleType() == type && s.getStatus() == SlotStatus.AVAILABLE) {
                count++;
            }
        }
        return count;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }

    @Override
    public String toString() {
        return name + " (" + category + ")";
    }
}