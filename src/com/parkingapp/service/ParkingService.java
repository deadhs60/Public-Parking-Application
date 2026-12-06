package com.parkingapp.service;

import com.parkingapp.model.*;
import com.parkingapp.service.NearestParkingFinder.LotRecommendation;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ParkingService {

    public static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    public static class SessionInfo {
        public final String token;
        public final UserAccount account;

        public SessionInfo(String token, UserAccount account) {
            this.token = token;
            this.account = account;
        }
    }

    private final List<ParkingLot> lots = new ArrayList<>();
    private final NearestParkingFinder finder = new NearestParkingFinder();
    private final Map<String, UserAccount> accounts = new ConcurrentHashMap<>();
    private final Map<String, SessionInfo> activeSessions = new ConcurrentHashMap<>();
    private final List<ParkingRecord> activityLogs = new CopyOnWriteArrayList<>();
    private final Map<String, ParkingRecord> activeSlotRecords = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private final long holdDurationSeconds = 180;

    public ParkingService() {
        seedAccounts();
        seedLots();
        scheduler.scheduleAtFixedRate(this::cleanupExpiredHolds, 5, 5, TimeUnit.SECONDS);
    }

    private void seedAccounts() {
        accounts.put("KA01AB1234", new UserAccount("KA01AB1234", "pass123", UserRole.COMMUTER, "Aarav Sharma"));
        accounts.put("KA05MN7890", new UserAccount("KA05MN7890", "pass123", UserRole.COMMUTER, "Priya Verma"));
        accounts.put("MH12PQ4321", new UserAccount("MH12PQ4321", "pass123", UserRole.COMMUTER, "Rohan Kulkarni"));

        accounts.put("OP01", new UserAccount("OP01", "admin123", UserRole.OPERATOR, "Gate Operator 01"));
        accounts.put("OP02", new UserAccount("OP02", "admin123", UserRole.OPERATOR, "Gate Operator 02"));
    }

    private void seedLots() {
        ParkingLot metro = new ParkingLot("L1", "Central Metro Parking", "Metro", 12.9716, 77.5946);
        ParkingLot mall = new ParkingLot("L2", "Orion City Mall Parking", "Mall", 12.9750, 77.5990);
        ParkingLot cinema = new ParkingLot("L3", "Cineplex Plaza Parking", "Cinema", 12.9680, 77.5910);
        ParkingLot station = new ParkingLot("L4", "South Railway Station Lot", "Station", 12.9640, 77.5975);

        addSlots(metro, 3, 3);
        addSlots(mall, 4, 3);
        addSlots(cinema, 3, 3);
        addSlots(station, 3, 4);

        lots.addAll(List.of(metro, mall, cinema, station));
    }

    private void addSlots(ParkingLot lot, int carCount, int bikeCount) {
        for (int i = 1; i <= carCount; i++) {
            lot.addSlot(new ParkingSlot("C-" + i, VehicleType.CAR));
        }
        for (int i = 1; i <= bikeCount; i++) {
            lot.addSlot(new ParkingSlot("B-" + i, VehicleType.BIKE));
        }
    }

    public SessionInfo createSession(String id, String password, UserRole expectedRole) {
        if (id == null || password == null) return null;
        UserAccount acc = accounts.get(id.trim().toUpperCase());
        if (acc != null && acc.getRole() == expectedRole && acc.verifyPassword(password)) {
            String token = UUID.randomUUID().toString();
            SessionInfo info = new SessionInfo(token, acc);
            activeSessions.put(token, info);
            return info;
        }
        return null;
    }

    public UserAccount getSessionAccount(String token) {
        if (token == null || token.isBlank()) return null;
        SessionInfo info = activeSessions.get(token.trim());
        return info != null ? info.account : null;
    }

    public void destroySession(String token) {
        if (token != null && !token.isBlank()) {
            activeSessions.remove(token.trim());
        }
    }

    public String registerCommuter(String vehicleNo, String password, String name) {
        if (name == null || name.trim().isEmpty()) {
            return "Full name is required.";
        }
        if (vehicleNo == null || vehicleNo.trim().length() < 4) {
            return "Please enter a valid vehicle number.";
        }
        if (password == null || password.length() < 4) {
            return "Password must be at least 4 characters long.";
        }
        String key = vehicleNo.trim().toUpperCase();
        if (accounts.containsKey(key)) {
            return "This vehicle number is already registered. Please log in.";
        }
        accounts.put(key, new UserAccount(key, password, UserRole.COMMUTER, name.trim()));
        return null;
    }

    public String lookupRegisteredName(String vehicleOrUserId) {
        if (vehicleOrUserId == null || vehicleOrUserId.isBlank()) return "Unknown User";
        UserAccount acc = accounts.get(vehicleOrUserId.trim().toUpperCase());
        if (acc != null && acc.getRole() == UserRole.COMMUTER) {
            return acc.getDisplayName();
        }
        return "New User (Unregistered)";
    }

    public double getTotalRevenue() {
        double sum = 0.0;
        for (ParkingRecord r : activityLogs) {
            if ("COMPLETED".equals(r.getStatus())) {
                sum += r.getAmountPaid();
            }
        }
        return sum;
    }

    private String slotKey(String lotId, String slotId) {
        return lotId + "::" + slotId;
    }

    private void cleanupExpiredHolds() {
        for (ParkingLot lot : lots) {
            for (ParkingSlot slot : lot.getSlots()) {
                String key = slotKey(lot.getId(), slot.getSlotId());
                ParkingRecord rec = activeSlotRecords.get(key);
                if (slot.expireHoldIfNeeded()) {
                    activeSlotRecords.remove(key);
                    if (rec != null) {
                        rec.setStatus("HOLD_EXPIRED");
                        rec.setCheckOutAt(Instant.now());
                        activityLogs.add(0, rec);
                    }
                }
            }
        }
    }

    public List<ParkingLot> getLots() {
        return Collections.unmodifiableList(lots);
    }

    public List<ParkingRecord> getActivityLogs() {
        return Collections.unmodifiableList(activityLogs);
    }

    public double calculateFee(VehicleType type, Instant start, Instant end) {
        if (start == null || end == null || end.isBefore(start)) {
            return type == VehicleType.CAR ? 30.0 : 15.0;
        }
        long minutes = Math.max(1, Duration.between(start, end).toMinutes());
        long blocks = Math.max(1, (minutes + 14) / 15);
        double ratePerBlock = (type == VehicleType.CAR) ? 10.0 : 5.0;
        return blocks * ratePerBlock;
    }

    public String maskReference(PaymentMode mode, String rawRef) {
        String clean = (rawRef == null) ? "" : rawRef.trim();
        if (mode == PaymentMode.CASH) return "CASH-COUNTER";
        if (clean.isEmpty()) return mode.name() + "-VERIFIED";
        if (clean.length() <= 4) return mode.name() + "-XXXX" + clean;
        return mode.name() + "-XXXX" + clean.substring(clean.length() - 4);
    }

    public synchronized String holdSlot(ParkingLot lot, String slotId, String vehicleOrUserId) {
        cleanupExpiredHolds();
        Optional<ParkingSlot> opt = findSlot(lot, slotId);
        if (opt.isEmpty()) return "No slot found.";
        ParkingSlot slot = opt.get();

        String cleanUser = vehicleOrUserId.trim().toUpperCase();
        if (slot.tryHold(cleanUser, holdDurationSeconds)) {
            String key = slotKey(lot.getId(), slotId);
            ParkingRecord rec = new ParkingRecord(
                    "REC-" + System.currentTimeMillis(),
                    lot.getId(), lot.getName(), slotId,
                    slot.getVehicleType(), cleanUser, "HELD_BOOKING", slot.getHeldAt()
            );
            activeSlotRecords.put(key, rec);
            return "OK: Slot " + slotId + " held at " + TIME_FMT.format(slot.getHeldAt());
        }
        return "CONFLICT: Slot " + slotId + " is already reserved or occupied.";
    }

    public synchronized String operatorCheckIn(ParkingLot lot, String slotId, String directVehicleId) {
        cleanupExpiredHolds();
        Optional<ParkingSlot> opt = findSlot(lot, slotId);
        if (opt.isEmpty()) return "No slot found.";
        ParkingSlot slot = opt.get();
        String key = slotKey(lot.getId(), slotId);

        if (slot.getStatus() == SlotStatus.HELD) {
            String heldUser = slot.getAssignedUserId();
            if (slot.checkIn(heldUser)) {
                String userLabel = lookupRegisteredName(heldUser);
                ParkingRecord rec = activeSlotRecords.computeIfAbsent(key, k -> new ParkingRecord(
                        "REC-" + System.currentTimeMillis(),
                        lot.getId(), lot.getName(), slotId,
                        slot.getVehicleType(), heldUser, "HELD_BOOKING", slot.getHeldAt()
                ));
                rec.setCheckInAt(slot.getCheckInAt());
                rec.setStatus("CHECKED_IN");
                return "OK: Held slot " + slotId + " checked-in | Vehicle: " + heldUser
                        + " | User: " + userLabel + " | Time: " + TIME_FMT.format(slot.getCheckInAt());
            }
        } else if (slot.getStatus() == SlotStatus.AVAILABLE) {
            String vehId = (directVehicleId == null || directVehicleId.trim().isEmpty())
                    ? "WALKIN-" + slotId
                    : directVehicleId.trim().toUpperCase();
            if (slot.checkIn(vehId)) {
                String userLabel = lookupRegisteredName(vehId);
                ParkingRecord rec = new ParkingRecord(
                        "REC-" + System.currentTimeMillis(),
                        lot.getId(), lot.getName(), slotId,
                        slot.getVehicleType(), vehId, "DIRECT_WALKIN", null
                );
                rec.setCheckInAt(slot.getCheckInAt());
                rec.setStatus("CHECKED_IN");
                activeSlotRecords.put(key, rec);
                return "OK: Walk-in checked-in | Vehicle: " + vehId
                        + " | User: " + userLabel + " | Slot: " + slotId
                        + " | Time: " + TIME_FMT.format(slot.getCheckInAt());
            }
        }
        return "FAILED: Slot is not available or held for check-in.";
    }

    public synchronized String quickWalkInCheckIn(ParkingLot lot, VehicleType type, String vehicleId) {
        if (vehicleId == null || vehicleId.trim().isEmpty()) {
            return "FAILED: Please enter the Direct Walk-In vehicle number first.";
        }
        String cleanVeh = vehicleId.trim().toUpperCase();
        for (ParkingSlot s : lot.getSlots()) {
            s.expireHoldIfNeeded();
            if (s.getVehicleType() == type && s.getStatus() == SlotStatus.AVAILABLE) {
                return operatorCheckIn(lot, s.getSlotId(), cleanVeh);
            }
        }
        return "FAILED: No vacant slots available for " + type + " in " + lot.getName() + ".";
    }

    public synchronized String operatorCheckOut(ParkingLot lot, String slotId, PaymentMode mode, String rawRef) {
        Optional<ParkingSlot> opt = findSlot(lot, slotId);
        if (opt.isEmpty()) return "Slot nahi mila.";
        ParkingSlot slot = opt.get();
        if (slot.getStatus() == SlotStatus.AVAILABLE) {
            return "Slot pehle se hi AVAILABLE hai.";
        }

        String key = slotKey(lot.getId(), slotId);
        ParkingRecord rec = activeSlotRecords.remove(key);
        Instant now = Instant.now();
        String userId = slot.getAssignedUserId();
        String userLabel = lookupRegisteredName(userId);
        Instant startForFee = (slot.getCheckInAt() != null) ? slot.getCheckInAt() : slot.getHeldAt();
        double fee = calculateFee(slot.getVehicleType(), startForFee, now);
        String maskedRef = maskReference(mode, rawRef);

        slot.checkOut();

        if (rec == null) {
            rec = new ParkingRecord(
                    "REC-" + System.currentTimeMillis(),
                    lot.getId(), lot.getName(), slotId,
                    slot.getVehicleType(), userId, "DIRECT_WALKIN", null
            );
            rec.setCheckInAt(startForFee);
        }
        rec.setCheckOutAt(now);
        rec.setAmountPaid(fee);
        rec.setPaymentMode(mode);
        rec.setPaymentRefMasked(maskedRef);
        rec.setStatus("COMPLETED");
        activityLogs.add(0, rec);

        return String.format(
                "Check-Out Complete!\nVehicle: %s (%s) | Slot: %s\nCheck-In: %s | Check-Out: %s\nAmount: ₹%.2f | Mode: %s (%s)",
                userId,
                userLabel,
                slotId,
                startForFee != null ? TIME_FMT.format(startForFee) : "N/A",
                TIME_FMT.format(now),
                fee,
                mode,
                maskedRef
        );
    }

    public List<LotRecommendation> getNearestAlternatives(ParkingLot currentLot, VehicleType type) {
        return finder.findNearestAvailable(
                lots, currentLot.getId(), currentLot.getLatitude(), currentLot.getLongitude(), type
        );
    }

    private Optional<ParkingSlot> findSlot(ParkingLot lot, String slotId) {
        return lot.getSlots().stream()
                .filter(s -> s.getSlotId().equals(slotId))
                .findFirst();
    }

    public void shutdown() {
        scheduler.shutdownNow();
    }
}