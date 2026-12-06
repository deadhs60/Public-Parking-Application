package com.parkingapp.ui;

import com.parkingapp.service.NearestParkingFinder.LotRecommendation;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class NearestLotsDialog extends JDialog {

    public NearestLotsDialog(Frame owner, String title, List<LotRecommendation> recommendations) {
        super(owner, title, true);
        setSize(520, 260);
        setLocationRelativeTo(owner);

        String[] columns = {"Parking Name", "Category", "Distance (km)", "Available Slots"};
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        for (LotRecommendation rec : recommendations) {
            model.addRow(new Object[]{
                rec.lot.getName(),
                rec.lot.getCategory(),
                String.format("%.2f km", rec.distanceKm),
                rec.availableSlots
            });
        }

        JTable table = new JTable(model);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JButton closeBtn = new JButton("Close");
        closeBtn.addActionListener(e -> dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(closeBtn);
        add(bottom, BorderLayout.SOUTH);
    }
}