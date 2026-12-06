package com.parkingapp.ui;

import com.parkingapp.model.*;
import com.parkingapp.service.NearestParkingFinder.LotRecommendation;
import com.parkingapp.service.ParkingService;

import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class MainFrame extends JFrame {

    private final ParkingService parkingService;
    private final CardLayout rootLayout = new CardLayout();
    private final JPanel rootPanel = new JPanel(rootLayout);

    private UserAccount currentUser;

    private final JLabel sessionLabel = new JLabel();
    private final JComboBox<ParkingLot> lotComboBox;
    private final JComboBox<VehicleType> vehicleComboBox;
    private final JTextField directVehicleField = new JTextField("", 10);
    private final JButton walkInCheckInBtn = new JButton("Check-In Walk-In");
    private final JButton nearestBtn = new JButton("Find Nearest Parking");
    private final JPanel slotsGridPanel = new JPanel(new GridLayout(0, 6, 6, 6));
    private final OccupancyGraphPanel graphPanel = new OccupancyGraphPanel();
    private final DefaultTableModel logTableModel;

    public MainFrame(ParkingService parkingService) {
        super("Public Parking Application");
        this.parkingService = parkingService;
        this.lotComboBox = new JComboBox<>(parkingService.getLots().toArray(new ParkingLot[0]));
        this.vehicleComboBox = new JComboBox<>(VehicleType.values());

        String[] logCols = {"Time In", "Time Out", "Lot", "Slot", "Vehicle", "User Name", "Type", "Amount (₹)", "Mode", "Status"};
        this.logTableModel = new DefaultTableModel(logCols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 740);
        setLocationRelativeTo(null);

        rootPanel.add(buildLoginRegisterPanel(), "AUTH");
        rootPanel.add(buildDashboardPanel(), "DASHBOARD");
        add(rootPanel);

        rootLayout.show(rootPanel, "AUTH");

        Timer timer = new Timer(2000, e -> {
            if (currentUser != null) {
                refreshDashboard();
            }
        });
        timer.start();
    }

    private JPanel buildLoginRegisterPanel() {
        JPanel outer = new JPanel(new GridBagLayout());
        outer.setBackground(new Color(241, 245, 249));

        JTabbedPane tabs = new JTabbedPane();
        tabs.setPreferredSize(new Dimension(470, 400));

        JPanel loginTab = new JPanel(new GridLayout(6, 2, 10, 10));
        loginTab.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JComboBox<UserRole> loginRole = new JComboBox<>(UserRole.values());
        JTextField loginId = new JTextField("KA01AB1234");
        JPasswordField loginPass = new JPasswordField("pass123");
        JButton loginBtn = new JButton("Login");

        loginRole.addActionListener(e -> {
            if (loginRole.getSelectedItem() == UserRole.OPERATOR) {
                loginId.setText("OP01");
                loginPass.setText("admin123");
            } else {
                loginId.setText("KA01AB1234");
                loginPass.setText("pass123");
            }
        });

        loginTab.add(new JLabel("Role:"));
        loginTab.add(loginRole);
        loginTab.add(new JLabel("Vehicle No. / Operator ID:"));
        loginTab.add(loginId);
        loginTab.add(new JLabel("Password:"));
        loginTab.add(loginPass);
        loginTab.add(new JLabel("Demo: KA01AB1234 / OP01"));
        loginTab.add(loginBtn);

        JLabel hintArea = new JLabel("<html><small>Commuter: KA01AB1234, KA05MN7890 (pass: pass123)<br>Operator: OP01, OP02 (pass: admin123)</small></html>");
        loginTab.add(hintArea);

        loginBtn.addActionListener(e -> {
            UserRole r = (UserRole) loginRole.getSelectedItem();
            var session = parkingService.createSession(loginId.getText(), new String(loginPass.getPassword()), r);
            if (session == null) {
                JOptionPane.showMessageDialog(this, "Invalid credentials or role mismatch.", "Login Failed", JOptionPane.ERROR_MESSAGE);
                return;
            }
            currentUser = session.account;
            rootLayout.show(rootPanel, "DASHBOARD");
            refreshDashboard();
        });

        // Register Tab (Name Mandatory)
        JPanel regTab = new JPanel(new GridLayout(5, 2, 10, 10));
        regTab.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JTextField regName = new JTextField();
        JTextField regVeh = new JTextField();
        JPasswordField regPass = new JPasswordField();
        JButton regBtn = new JButton("Register Commuter");

        regTab.add(new JLabel("Full Name (Required)*:"));
        regTab.add(regName);
        regTab.add(new JLabel("Vehicle Number (Required)*:"));
        regTab.add(regVeh);
        regTab.add(new JLabel("Password (Required)*:"));
        regTab.add(regPass);
        regTab.add(new JLabel(""));
        regTab.add(regBtn);

        regBtn.addActionListener(e -> {
            String err = parkingService.registerCommuter(regVeh.getText(), new String(regPass.getPassword()), regName.getText());
            if (err != null) {
                JOptionPane.showMessageDialog(this, err, "Registration Error", JOptionPane.WARNING_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Account registered! Please sign in from the Login tab.", "Success", JOptionPane.INFORMATION_MESSAGE);
                loginRole.setSelectedItem(UserRole.COMMUTER);
                loginId.setText(regVeh.getText().trim().toUpperCase());
                loginPass.setText(new String(regPass.getPassword()));
                tabs.setSelectedIndex(0);
            }
        });

        tabs.addTab("Login", loginTab);
        tabs.addTab("Register (Commuter)", regTab);
        outer.add(tabs);
        return outer;
    }

    private JPanel buildDashboardPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton logoutBtn = new JButton("Logout");
        logoutBtn.addActionListener(e -> {
            currentUser = null;
            directVehicleField.setText("");
            rootLayout.show(rootPanel, "AUTH");
        });

        walkInCheckInBtn.addActionListener(e -> {
            ParkingLot lot = (ParkingLot) lotComboBox.getSelectedItem();
            VehicleType type = (VehicleType) vehicleComboBox.getSelectedItem();
            if (lot == null || type == null) return;
            String msg = parkingService.quickWalkInCheckIn(lot, type, directVehicleField.getText());
            JOptionPane.showMessageDialog(this, msg);
            if (msg.startsWith("OK:")) {
                directVehicleField.setText("");
            }
            refreshDashboard();
        });

        topBar.add(sessionLabel);
        topBar.add(new JLabel("Lot:"));
        topBar.add(lotComboBox);
        topBar.add(new JLabel("Type:"));
        topBar.add(vehicleComboBox);
        topBar.add(new JLabel("Direct Walk-In Veh:"));
        topBar.add(directVehicleField);
        topBar.add(walkInCheckInBtn);
        topBar.add(nearestBtn);
        topBar.add(logoutBtn);

        lotComboBox.addActionListener(e -> refreshDashboard());
        vehicleComboBox.addActionListener(e -> refreshDashboard());
        nearestBtn.addActionListener(e -> showNearestDialog());

        panel.add(topBar, BorderLayout.NORTH);

        JPanel centerSplit = new JPanel(new BorderLayout(8, 8));
        slotsGridPanel.setBorder(BorderFactory.createTitledBorder("Slots"));
        centerSplit.add(new JScrollPane(slotsGridPanel), BorderLayout.CENTER);

        graphPanel.setPreferredSize(new Dimension(280, 220));
        centerSplit.add(graphPanel, BorderLayout.EAST);

        panel.add(centerSplit, BorderLayout.CENTER);

        JTable logTable = new JTable(logTableModel);
        JScrollPane logScroll = new JScrollPane(logTable);
        logScroll.setPreferredSize(new Dimension(0, 195));
        logScroll.setBorder(BorderFactory.createTitledBorder("Operator Audit Log (Check-In / Check-Out / Payment)"));
        panel.add(logScroll, BorderLayout.SOUTH);

        return panel;
    }

    private void refreshDashboard() {
        if (currentUser == null) return;
        ParkingLot lot = (ParkingLot) lotComboBox.getSelectedItem();
        VehicleType type = (VehicleType) vehicleComboBox.getSelectedItem();
        if (lot == null || type == null) return;

        boolean isOperator = currentUser.getRole() == UserRole.OPERATOR;
        sessionLabel.setText(currentUser.getDisplayName() + " [" + currentUser.getRole() + "]");

        directVehicleField.setVisible(isOperator);
        walkInCheckInBtn.setVisible(isOperator);

        int vacantCount = lot.getAvailableCount(type);
        nearestBtn.setVisible(!isOperator || vacantCount == 0);
        nearestBtn.setText(vacantCount == 0 ? "LOT FULL! Find Nearest Parking" : "Find Nearest Parking");

        int avail = 0, held = 0, occ = 0;
        slotsGridPanel.removeAll();
        for (ParkingSlot s : lot.getSlots()) {
            if (s.getStatus() == SlotStatus.AVAILABLE) avail++;
            else if (s.getStatus() == SlotStatus.HELD) held++;
            else if (s.getStatus() == SlotStatus.OCCUPIED) occ++;

            if (s.getVehicleType() == type) {
                slotsGridPanel.add(buildSlotCard(lot, s, isOperator));
            }
        }

        int totalSlots = Math.max(1, avail + held + occ);
        int occPct = (int) Math.round(((held + occ) * 100.0) / totalSlots);
        graphPanel.setStats(avail, held, occ, occPct, parkingService.getTotalRevenue(), lot.getName());

        logTableModel.setRowCount(0);
        for (ParkingRecord r : parkingService.getActivityLogs()) {
            logTableModel.addRow(new Object[]{
                    r.getCheckInAt() != null ? ParkingService.TIME_FMT.format(r.getCheckInAt()) : "-",
                    r.getCheckOutAt() != null ? ParkingService.TIME_FMT.format(r.getCheckOutAt()) : "-",
                    r.getLotName(),
                    r.getSlotId(),
                    r.getVehicleOrUserId(),
                    parkingService.lookupRegisteredName(r.getVehicleOrUserId()),
                    r.getEntryType(),
                    r.getAmountPaid() > 0 ? String.format("%.2f", r.getAmountPaid()) : "-",
                    r.getPaymentMode() != null ? r.getPaymentMode() + " (" + r.getPaymentRefMasked() + ")" : "-",
                    r.getStatus()
            });
        }

        slotsGridPanel.revalidate();
        slotsGridPanel.repaint();
    }

    private JPanel buildSlotCard(ParkingLot lot, ParkingSlot slot, boolean isOperator) {
        JPanel card = new JPanel(new BorderLayout(2, 2));
        card.setPreferredSize(new Dimension(145, 92));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.GRAY),
                BorderFactory.createEmptyBorder(4, 5, 4, 5)
        ));
        card.setBackground(switch (slot.getStatus()) {
            case AVAILABLE -> new Color(220, 252, 231);
            case HELD -> new Color(254, 249, 195);
            case OCCUPIED -> new Color(254, 226, 226);
        });

        // Commuter ko sirf status dikhega; Operator ko vehicle + user name bhi dikhega
        String detailLine;
        if (isOperator && slot.getAssignedUserId() != null) {
            detailLine = slot.getAssignedUserId() + " | " + parkingService.lookupRegisteredName(slot.getAssignedUserId());
        } else if (slot.getStatus() == SlotStatus.HELD && slot.getHeldAt() != null) {
            detailLine = "Held " + ParkingService.TIME_FMT.format(slot.getHeldAt());
        } else if (slot.getStatus() == SlotStatus.OCCUPIED && slot.getCheckInAt() != null) {
            detailLine = "In " + ParkingService.TIME_FMT.format(slot.getCheckInAt());
        } else {
            detailLine = "Ready";
        }

        JLabel titleLbl = new JLabel(slot.getSlotId() + " • " + slot.getStatus());
        titleLbl.setFont(titleLbl.getFont().deriveFont(Font.BOLD, 11f));

        JLabel subLbl = new JLabel(detailLine);
        subLbl.setFont(subLbl.getFont().deriveFont(10f));

        JPanel info = new JPanel(new GridLayout(2, 1));
        info.setOpaque(false);
        info.add(titleLbl);
        info.add(subLbl);
        card.add(info, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 2, 0));
        btns.setOpaque(false);

        if (!isOperator) {
            JButton holdBtn = new JButton("Hold");
            holdBtn.setMargin(new Insets(1, 6, 1, 6));
            holdBtn.setEnabled(slot.getStatus() == SlotStatus.AVAILABLE);
            holdBtn.addActionListener(e -> {
                String msg = parkingService.holdSlot(lot, slot.getSlotId(), currentUser.getId());
                JOptionPane.showMessageDialog(this, msg);
                refreshDashboard();
            });
            btns.add(holdBtn);
        } else {
            JButton inBtn = new JButton("In");
            JButton outBtn = new JButton("Out");
            inBtn.setMargin(new Insets(1, 5, 1, 5));
            outBtn.setMargin(new Insets(1, 5, 1, 5));
            inBtn.setEnabled(slot.getStatus() == SlotStatus.AVAILABLE || slot.getStatus() == SlotStatus.HELD);
            outBtn.setEnabled(slot.getStatus() == SlotStatus.OCCUPIED);

            inBtn.addActionListener(e -> {
                String msg = parkingService.operatorCheckIn(lot, slot.getSlotId(), directVehicleField.getText());
                JOptionPane.showMessageDialog(this, msg);
                directVehicleField.setText("");
                refreshDashboard();
            });
            outBtn.addActionListener(e -> showCheckOutDialog(lot, slot));

            btns.add(inBtn);
            btns.add(outBtn);
        }

        card.add(btns, BorderLayout.SOUTH);
        return card;
    }

    private void showCheckOutDialog(ParkingLot lot, ParkingSlot slot) {
        JComboBox<PaymentMode> modeBox = new JComboBox<>(PaymentMode.values());
        JTextField refField = new JTextField();
        String userName = parkingService.lookupRegisteredName(slot.getAssignedUserId());
        Object[] fields = {
                "Slot: " + slot.getSlotId() + " | Veh: " + slot.getAssignedUserId() + " (" + userName + ")",
                "Payment Mode:", modeBox,
                "Payment Ref / Receipt Tag (Optional):", refField
        };
        int res = JOptionPane.showConfirmDialog(this, fields, "Complete Check-Out & Payment", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            String receipt = parkingService.operatorCheckOut(
                    lot, slot.getSlotId(), (PaymentMode) modeBox.getSelectedItem(), refField.getText()
            );
            JOptionPane.showMessageDialog(this, receipt, "Payment & Check-Out Summary", JOptionPane.INFORMATION_MESSAGE);
            refreshDashboard();
        }
    }

    private void showNearestDialog() {
        ParkingLot lot = (ParkingLot) lotComboBox.getSelectedItem();
        VehicleType type = (VehicleType) vehicleComboBox.getSelectedItem();
        if (lot == null || type == null) return;
        List<LotRecommendation> list = parkingService.getNearestAlternatives(lot, type);
        new NearestLotsDialog(this, "Nearest Available Parking (" + type + ")", list).setVisible(true);
    }

    private static class OccupancyGraphPanel extends JPanel {
        private int available, held, occupied, occPercent;
        private double revenue;
        private String lotTitle = "";

        void setStats(int available, int held, int occupied, int occPercent, double revenue, String lotTitle) {
            this.available = available;
            this.held = held;
            this.occupied = occupied;
            this.occPercent = occPercent;
            this.revenue = revenue;
            this.lotTitle = lotTitle;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setFont(g2.getFont().deriveFont(Font.BOLD, 12f));
            g2.drawString("Occupancy: " + lotTitle + " (" + occPercent + "%)", 12, 22);
            g2.drawString(String.format("Total Revenue: ₹%.2f", revenue), 12, 40);

            int total = Math.max(1, available + held + occupied);
            int maxBarW = Math.max(60, getWidth() - 100);

            drawBar(g2, 12, 72, maxBarW, "Vacant", available, total, new Color(34, 197, 94));
            drawBar(g2, 12, 118, maxBarW, "Held", held, total, new Color(234, 179, 8));
            drawBar(g2, 12, 164, maxBarW, "Occupied", occupied, total, new Color(239, 68, 68));
        }

        private void drawBar(Graphics2D g2, int x, int y, int maxW, String label, int val, int total, Color color) {
            g2.setColor(Color.DARK_GRAY);
            g2.drawString(label + " (" + val + ")", x, y - 4);
            g2.setColor(new Color(229, 231, 235));
            g2.fillRect(x, y, maxW, 18);
            int w = (int) ((val / (double) total) * maxW);
            g2.setColor(color);
            g2.fillRect(x, y, w, 18);
        }
    }
}