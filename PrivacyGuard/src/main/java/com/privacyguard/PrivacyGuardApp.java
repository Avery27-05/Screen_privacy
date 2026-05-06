package com.privacyguard;

import com.privacyguard.core.CameraService;
import com.privacyguard.core.FaceDetectionService;
import com.privacyguard.core.SessionManager;
import com.privacyguard.ui.MainWindow;
import com.privacyguard.util.OpenCVLoader;

import javax.swing.*;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * PrivacyGuard — Entry point.
 *
 * Boots the native OpenCV library, wires together the core services,
 * and launches the Swing UI on the Event Dispatch Thread.
 */
public class PrivacyGuardApp {

    private static final Logger LOGGER = Logger.getLogger(PrivacyGuardApp.class.getName());

    public static void main(String[] args) {
        // ── 1. Load native OpenCV library ──────────────────────────────────
        try {
            OpenCVLoader.load();
        } catch (UnsatisfiedLinkError | RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Failed to load OpenCV native library", e);
            JOptionPane.showMessageDialog(
                    null,
                    "Could not load OpenCV native library.\n\n"
                  + "Make sure you have run the setup script and that\n"
                  + "-Djava.library.path points to the OpenCV native directory.\n\n"
                  + "Details: " + e.getMessage(),
                    "PrivacyGuard — Startup Error",
                    JOptionPane.ERROR_MESSAGE
            );
            System.exit(1);
        }

        // ── 2. Apply a clean cross-platform look-and-feel ──────────────────
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { /* Fall back to Metal */ }

        // ── 3. Wire services ───────────────────────────────────────────────
        SessionManager   sessionManager   = new SessionManager();
        FaceDetectionService faceService  = new FaceDetectionService();
        CameraService    cameraService    = new CameraService(faceService, sessionManager);

        // ── 4. Launch UI on EDT ────────────────────────────────────────────
        SwingUtilities.invokeLater(() -> {
            MainWindow window = new MainWindow(cameraService, sessionManager);
            window.setVisible(true);

            // Ensure camera is released when the window is closed
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                LOGGER.info("Shutdown hook: releasing resources...");
                cameraService.stop();
                sessionManager.endSession();
            }, "PrivacyGuard-Shutdown"));
        });
    }
}
