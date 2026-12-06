package com.parkingapp.service;

import com.parkingapp.model.ParkingLot;
import com.parkingapp.model.VehicleType;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class NearestParkingFinder {

    public static class LotRecommendation {
        public final ParkingLot lot;
        public final double distanceKm;
        public final int availableSlots;

        public LotRecommendation(ParkingLot lot, double distanceKm, int availableSlots) {
            this.lot = lot;
            this.distanceKm = distanceKm;
            this.availableSlots = availableSlots;
        }
    }

    public List<LotRecommendation> findNearestAvailable(
            List<ParkingLot> allLots,
            String excludeLotId,
            double userLat,
            double userLon,
            VehicleType type) {

        return allLots.stream()
                .filter(lot -> !lot.getId().equals(excludeLotId))
                .map(lot -> new LotRecommendation(
                        lot,
                        distanceKm(userLat, userLon, lot.getLatitude(), lot.getLongitude()),
                        lot.getAvailableCount(type)
                ))
                .filter(rec -> rec.availableSlots > 0)
                .sorted(Comparator.comparingDouble(rec -> rec.distanceKm))
                .collect(Collectors.toList());
    }

    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}