package com.privacyguard.ui;

import com.privacyguard.core.CameraService;
import com.privacyguard.core.FrameResult;
import com.privacyguard.core.SessionManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * MainWindow
 *
 * The application's primary Swing frame.  Hosts:
 * <ul>
 *   <li>{@link CameraPanel} — live feed / privacy black-screen</li>
 *   <li>A status bar showing face count, privacy state, and session stats</li>
 *   <li>Start / Stop camera buttons</li>
 * </ul>
 *
 * <h3>Threading</h3>
 * Created on the EDT.  Frame callbacks arrive on the camera thread and are
 * forwarded to the EDT via {@link SwingUtilities#invokeLater}.
 */
public class MainWindow extends JFrame {

    private static final Logger LOGGER = Logger.getLogger(MainWindow.class.getName());

    // ── Palette ────────────────────────────────────────────────────────────
    private static final Color BG_DARK       = new Color(15,  17,  23);
    private static final Color BG_PANEL      = new Color(22,  25,  35);
    private static final Color ACCENT_GREEN  = new Color(0,  230, 118);
    private static final Color ACCENT_RED    = new Color(255, 61,  87);
    private static final Color ACCENT_AMBER  = new Color(255, 180,   0);
    private static final Color TEXT_PRIMARY  = new Color(230, 235, 245);
    private static final Color TEXT_MUTED    = new Color(120, 130, 150);
    private static final Font  FONT_MONO     = new Font(Font.MONOSPACED, Font.PLAIN, 12);
    private static final Font  FONT_TITLE    = new Font(Font.SANS_SERIF, Font.BOLD,  18);
    private static final Font  FONT_LABEL    = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

    // ── Services ───────────────────────────────────────────────────────────
    private final CameraService  cameraService;
    private final SessionManager sessionManager;

    // ── UI components ──────────────────────────────────────────────────────
    private CameraPanel  cameraPanel;
    private JLabel       lblStatus;
    private JLabel       lblFaceCount;
    private JLabel       lblPrivacyState;
    private JLabel       lblFrames;
    private JLabel       lblPrivacyEvents;
    private JButton      btnStart;
    private JButton      btnStop;

    // ── Constructor ────────────────────────────────────────────────────────

    public MainWindow(CameraService cameraService, SessionManager sessionManager) {
        super("PrivacyGuard — Environment Monitor");
        this.cameraService  = cameraService;
        this.sessionManager = sessionManager;

        buildUI();
        wireListeners();
    }

    // ── UI Construction ────────────────────────────────────────────────────

    private void buildUI() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setBackground(BG_DARK);
        getContentPane().setBackground(BG_DARK);
        setLayout(new BorderLayout(0, 0));

        // ── Title bar ──────────────────────────────────────────────────────
        JPanel titleBar = new JPanel(new BorderLayout());
        titleBar.setBackground(BG_PANEL);
        titleBar.setBorder(new EmptyBorder(12, 16, 12, 16));

        JLabel title = new JLabel("🔒  PrivacyGuard");
        title.setFont(FONT_TITLE);
        title.setForeground(TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Real-time face monitoring · Local processing · Zero data retention");
        subtitle.setFont(FONT_LABEL);
        subtitle.setForeground(TEXT_MUTED);

        titleBar.add(title,    BorderLayout.WEST);
        titleBar.add(subtitle, BorderLayout.EAST);

        // ── Camera view ────────────────────────────────────────────────────
        cameraPanel = new CameraPanel();
        cameraPanel.setPreferredSize(new Dimension(640, 480));

        // ── Stats panel ────────────────────────────────────────────────────
        JPanel statsPanel = buildStatsPanel();

        // ── Button bar ─────────────────────────────────────────────────────
        JPanel buttonBar = buildButtonBar();

        // ── Status bar ─────────────────────────────────────────────────────
        lblStatus = new JLabel("  Ready — press Start to begin monitoring");
        lblStatus.setFont(FONT_MONO);
        lblStatus.setForeground(TEXT_MUTED);
        lblStatus.setBorder(new EmptyBorder(4, 8, 4, 8));
        lblStatus.setBackground(new Color(10, 12, 18));
        lblStatus.setOpaque(true);

        // ── Layout ─────────────────────────────────────────────────────────
        add(titleBar,   BorderLayout.NORTH);
        add(cameraPanel, BorderLayout.CENTER);
        add(statsPanel, BorderLayout.EAST);
        add(buttonBar,  BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);   // centre on screen
        setMinimumSize(new Dimension(860, 560));
    }

    private JPanel buildStatsPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(BG_PANEL);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(16, 12, 16, 12));
        panel.setPreferredSize(new Dimension(200, 480));

        // ── Privacy status indicator ───────────────────────────────────────
        lblPrivacyState = makeStat("PRIVACY", "INACTIVE", TEXT_MUTED);

        // ── Face count ────────────────────────────────────────────────────
        lblFaceCount    = makeStat("FACES DETECTED", "—", TEXT_MUTED);

        // ── Counters ──────────────────────────────────────────────────────
        lblFrames        = makeStat("FRAMES",          "0", TEXT_MUTED);
        lblPrivacyEvents = makeStat("PRIVACY EVENTS",  "0", TEXT_MUTED);

        panel.add(sectionLabel("DETECTION"));
        panel.add(Box.createVerticalStrut(8));
        panel.add(lblPrivacyState);
        panel.add(Box.createVerticalStrut(6));
        panel.add(lblFaceCount);
        panel.add(Box.createVerticalStrut(20));
        panel.add(sectionLabel("SESSION STATS"));
        panel.add(Box.createVerticalStrut(8));
        panel.add(lblFrames);
        panel.add(Box.createVerticalStrut(6));
        panel.add(lblPrivacyEvents);
        panel.add(Box.createVerticalGlue());

        // Privacy legend
        panel.add(Box.createVerticalStrut(16));
        panel.add(legendItem("●", ACCENT_GREEN, " Safe — 0-1 person"));
        panel.add(Box.createVerticalStrut(4));
        panel.add(legendItem("●", ACCENT_RED,   " Alert — 2+ people"));

        return panel;
    }

    private JPanel buildButtonBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        bar.setBackground(BG_PANEL);

        btnStart = styledButton("▶  Start Monitoring", ACCENT_GREEN, BG_DARK);
        btnStop  = styledButton("■  Stop",             ACCENT_RED,   BG_DARK);
        btnStop.setEnabled(false);

        bar.add(btnStart);
        bar.add(btnStop);
        return bar;
    }

    // ── Event wiring ───────────────────────────────────────────────────────

    private void wireListeners() {
        // Window close → stop camera cleanly
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                handleStop();
                dispose();
                System.exit(0);
            }
        });

        // Start button
        btnStart.addActionListener(e -> handleStart());

        // Stop button
        btnStop.addActionListener(e -> handleStop());

        // Camera frame callback
        cameraService.addFrameListener(this::onFrameResult);
    }

    // ── Action handlers ────────────────────────────────────────────────────

    private void handleStart() {
        try {
            cameraService.start();
            btnStart.setEnabled(false);
            btnStop.setEnabled(true);
            lblStatus.setText("  Monitoring active…");
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Cannot start camera", ex);
            JOptionPane.showMessageDialog(this,
                "Could not open webcam:\n" + ex.getMessage(),
                "Camera Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleStop() {
        cameraService.stop();
        cameraPanel.clear();
        btnStart.setEnabled(true);
        btnStop.setEnabled(false);
        lblStatus.setText("  Monitoring stopped. Session data cleared.");
        resetStats();
    }

    // ── Frame callback (camera thread → EDT) ──────────────────────────────

    private void onFrameResult(FrameResult result) {
        SwingUtilities.invokeLater(() -> {
            cameraPanel.update(result);
            updateStats(result);
        });
    }

    private void updateStats(FrameResult result) {
        int  fc      = result.getFaceCount();
        boolean priv = result.isPrivacyScreenActive();

        lblFaceCount.setText(String.valueOf(fc));
        lblFaceCount.setForeground(fc > 1 ? ACCENT_RED : ACCENT_GREEN);

        if (priv) {
            lblPrivacyState.setText("⚠  ACTIVE");
            lblPrivacyState.setForeground(ACCENT_RED);
        } else {
            lblPrivacyState.setText("✔  SAFE");
            lblPrivacyState.setForeground(ACCENT_GREEN);
        }

        lblFrames.setText(String.valueOf(sessionManager.getTotalFrames()));
        lblPrivacyEvents.setText(String.valueOf(sessionManager.getPrivacyActivations()));
    }

    private void resetStats() {
        lblFaceCount.setText("—");
        lblFaceCount.setForeground(TEXT_MUTED);
        lblPrivacyState.setText("INACTIVE");
        lblPrivacyState.setForeground(TEXT_MUTED);
        lblFrames.setText("0");
        lblPrivacyEvents.setText("0");
    }

    // ── Builder helpers ────────────────────────────────────────────────────

    private JLabel makeStat(String label, String value, Color valueColor) {
        JPanel wrapper = new JPanel();
        wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
        wrapper.setBackground(BG_PANEL);
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        lbl.setForeground(TEXT_MUTED);

        JLabel val = new JLabel(value);
        val.setFont(new Font(Font.MONOSPACED, Font.BOLD, 18));
        val.setForeground(valueColor);

        wrapper.add(lbl);
        wrapper.add(val);
        return val; // we return the value label so callers can update it
    }

    private JLabel sectionLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
        lbl.setForeground(new Color(80, 95, 120));
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private JPanel legendItem(String bullet, Color color, String text) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setBackground(BG_PANEL);
        JLabel b = new JLabel(bullet);
        b.setForeground(color);
        b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        JLabel t = new JLabel(text);
        t.setForeground(TEXT_MUTED);
        t.setFont(FONT_LABEL);
        row.add(b);
        row.add(t);
        return row;
    }

    private JButton styledButton(String text, Color fg, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        btn.setForeground(fg);
        btn.setBackground(bg);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(180, 36));
        return btn;
    }
}
