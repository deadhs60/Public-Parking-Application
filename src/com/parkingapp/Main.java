package com.parkingapp;

import com.parkingapp.net.LanParkingServer;
import com.parkingapp.service.ParkingService;
import com.parkingapp.ui.MainFrame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        ParkingService service = new ParkingService();
        LanParkingServer server = new LanParkingServer(service, 8080);

        try {
            server.start();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    null,
                    "Unable to start LAN Server. Port 8080 might be busy: " + ex.getMessage(),
                    "Server Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(service);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    server.stop();
                    service.shutdown();
                }
            });
            frame.setVisible(true);
        });
    }
}