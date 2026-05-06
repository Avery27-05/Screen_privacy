package com.privacyguard.ui;

import com.privacyguard.core.FrameResult;
import com.privacyguard.util.MatToBufferedImage;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * CameraPanel
 *
 * A custom {@link JPanel} that displays either:
 * <ul>
 *   <li>The live camera feed (when only 0 or 1 person is detected), or</li>
 *   <li>A full black "privacy screen" with a warning message (when 2+ faces
 *       are detected).</li>
 * </ul>
 *
 * <h3>Rendering</h3>
 * The panel paints directly in {@link #paintComponent(Graphics)}.  The
 * current {@link BufferedImage} is held in a {@code volatile} field so that
 * the camera thread can update it while the EDT paints without explicit
 * synchronisation overhead.
 *
 * <h3>Idle state</h3>
 * Before monitoring starts (or after it stops) the panel shows a dark
 * placeholder with instructions.
 */
public class CameraPanel extends JPanel {

    private static final Logger LOGGER = Logger.getLogger(CameraPanel.class.getName());

    // ── Palette ────────────────────────────────────────────────────────────
    private static final Color  BG_IDLE       = new Color(12, 14, 22);
    private static final Color  BG_PRIVACY    = Color.BLACK;
    private static final Color  COL_WARNING   = new Color(255, 61, 87);
    private static final Color  COL_HINT      = new Color(90, 100, 120);
    private static final Font   FONT_WARN     = new Font(Font.SANS_SERIF, Font.BOLD,  22);
    private static final Font   FONT_HINT     = new Font(Font.SANS_SERIF, Font.PLAIN, 14);

    // ── State ──────────────────────────────────────────────────────────────
    /** The most recently decoded camera frame, or {@code null} if idle. */
    private volatile BufferedImage currentFrame;
    /** Whether the privacy screen is currently active. */
    private volatile boolean privacyActive;

    // ── Constructor ────────────────────────────────────────────────────────

    public CameraPanel() {
        setBackground(BG_IDLE);
        setDoubleBuffered(true);
    }

    // ── Public API ─────────────────────────────────────────────────────────

    /**
     * Updates the displayed content from a {@link FrameResult}.
     * Safe to call from the camera background thread.
     */
    public void update(FrameResult result) {
        privacyActive = result.isPrivacyScreenActive();

        if (!privacyActive) {
            try {
                BufferedImage img = MatToBufferedImage.convert(result.getFrame());
                currentFrame = img;
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Frame conversion failed", e);
            }
        }

        // Release the native Mat memory
        result.getFrame().release();
        repaint();
    }

    /** Clears the display (called when monitoring is stopped). */
    public void clear() {
        currentFrame  = null;
        privacyActive = false;
        repaint();
    }

    // ── Painting ───────────────────────────────────────────────────────────

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        if (privacyActive) {
            paintPrivacyScreen(g2, w, h);
        } else if (currentFrame != null) {
            paintLiveFeed(g2, w, h);
        } else {
            paintIdleScreen(g2, w, h);
        }
    }

    // ── Private paint helpers ──────────────────────────────────────────────

    /** Live webcam feed — scaled to fill the panel while preserving aspect ratio. */
    private void paintLiveFeed(Graphics2D g2, int w, int h) {
        BufferedImage frame = currentFrame;
        if (frame == null) return;

        int fw = frame.getWidth();
        int fh = frame.getHeight();
        double scale = Math.min((double) w / fw, (double) h / fh);
        int dw = (int) (fw * scale);
        int dh = (int) (fh * scale);
        int x  = (w - dw) / 2;
        int y  = (h - dh) / 2;

        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, w, h);
        g2.drawImage(frame, x, y, dw, dh, null);

        // Subtle "LIVE" badge
        g2.setColor(new Color(0, 200, 90, 200));
        g2.fillRoundRect(8, 8, 50, 22, 8, 8);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        g2.drawString("● LIVE", 13, 23);
    }

    /**
     * Full-screen privacy overlay — black background with a centred warning.
     * Animated pulsing is achieved by a lightweight opacity sine using the
     * system clock.
     */
    private void paintPrivacyScreen(Graphics2D g2, int w, int h) {
        g2.setColor(BG_PRIVACY);
        g2.fillRect(0, 0, w, h);

        // Pulsing glow behind the icon
        long t = System.currentTimeMillis();
        float pulse = (float) (0.45 + 0.25 * Math.sin(t / 500.0));
        g2.setColor(new Color(1f, 0.24f, 0.34f, pulse * 0.25f));
        g2.fillOval(w / 2 - 70, h / 2 - 100, 140, 140);

        // Lock icon (Unicode fallback: 🔒 or text)
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 52));
        g2.setColor(COL_WARNING);
        drawCentred(g2, "⚠", w, h / 2 - 50);

        // Main message
        g2.setFont(FONT_WARN);
        g2.setColor(COL_WARNING);
        drawCentred(g2, "PRIVACY SCREEN ACTIVE", w, h / 2 + 20);

        // Sub-message
        g2.setFont(FONT_HINT);
        g2.setColor(COL_HINT);
        drawCentred(g2, "Multiple faces detected — content hidden for your privacy", w, h / 2 + 50);
        drawCentred(g2, "Screen will restore automatically when only you are present", w, h / 2 + 72);

        // Request a repaint to keep the pulse animation running
        repaint(80);
    }

    /** Dark placeholder shown before monitoring starts. */
    private void paintIdleScreen(Graphics2D g2, int w, int h) {
        g2.setColor(BG_IDLE);
        g2.fillRect(0, 0, w, h);

        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        g2.setColor(new Color(60, 72, 95));
        drawCentred(g2, "Camera inactive", w, h / 2 - 12);

        g2.setFont(FONT_HINT);
        g2.setColor(new Color(45, 55, 72));
        drawCentred(g2, "Press  ▶ Start Monitoring  to begin", w, h / 2 + 14);
    }

    /** Draws a string centred horizontally at y. */
    private void drawCentred(Graphics2D g2, String text, int panelWidth, int y) {
        FontMetrics fm = g2.getFontMetrics();
        int x = (panelWidth - fm.stringWidth(text)) / 2;
        g2.drawString(text, x, y);
    }
}
