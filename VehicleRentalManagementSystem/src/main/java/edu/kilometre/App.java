package edu.kilometre;

import edu.kilometre.data.Database;
import edu.kilometre.service.RentalService;
import edu.kilometre.ui.DeskFrame;
import javax.swing.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;

public final class App {
    private App() {
    }

    public static void main(String[] args) {
        Clock clock = Clock.systemDefaultZone();
        try {
            Path location = Path.of(App.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path usual = java.nio.file.Files.isRegularFile(location) ? location.getParent().resolve("data")
                    : Path.of("data");
            Path data = Path.of(System.getProperty("kilometre.data", usual.toString()));
            Database database = new Database(data, LocalDate.now(clock));
            SwingUtilities.invokeLater(() -> {
                DeskFrame.installStyle();
                DeskFrame frame = new DeskFrame(new RentalService(database, clock));
                frame.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosed(WindowEvent event) {
                        try {
                            database.close();
                        } catch (SQLException ex) {
                            ex.printStackTrace(System.err);
                        }
                    }
                });
                frame.setVisible(true);
            });
        } catch (Exception ex) {
            ex.printStackTrace(System.err);
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Could not open the local rental database. Extract the full ZIP to a writable folder, keep lib beside the JAR, and close any other running instance.",
                    "Kilometre could not start", JOptionPane.ERROR_MESSAGE));
        }
    }
}

