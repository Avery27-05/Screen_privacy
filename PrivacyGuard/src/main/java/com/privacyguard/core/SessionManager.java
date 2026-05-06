package com.privacyguard.core;

import com.privacyguard.ui.BlackoutWindow;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * SessionManager
 *
 * Tracks runtime statistics for the current monitoring session entirely in
 * memory.  No data is ever written to disk or transmitted over a network.
 *
 * <h3>What is stored</h3>
 * <ul>
 *   <li>Session start/end timestamps</li>
 *   <li>Per-frame face-count snapshots (capped at {@code MAX_SNAPSHOTS})</li>
 *   <li>Cumulative counters for total frames, privacy-screen activations,
 *       and maximum simultaneous faces observed</li>
 * </ul>
 *
 * <h3>Privacy guarantee</h3>
 * {@link #endSession()} clears all collected data.  The same effect is
 * achieved automatically via the JVM shutdown hook registered in
 * {@link com.privacyguard.PrivacyGuardApp}.
 */
public class SessionManager {

    private static final Logger LOGGER = Logger.getLogger(SessionManager.class.getName());

    /** Maximum number of per-frame snapshots retained in memory. */
    private static final int MAX_SNAPSHOTS = 10_000;

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss")
                             .withZone(ZoneId.systemDefault());

    // ── Session state ──────────────────────────────────────────────────────
    private volatile Instant sessionStart;
    private volatile Instant sessionEnd;
    private volatile boolean active = false;

    private BlackoutWindow blackout = new BlackoutWindow();

    private final List<FaceSnapshot>  snapshots          = new ArrayList<>();
    private final AtomicInteger       totalFrames        = new AtomicInteger(0);
    private final AtomicInteger       privacyActivations = new AtomicInteger(0);
    private final AtomicInteger       maxFacesSeen       = new AtomicInteger(0);

    // ── Public API ─────────────────────────────────────────────────────────

    /** Called by {@link CameraService#start()} when a monitoring session begins. */
    public synchronized void startSession() {
        clearData();
        sessionStart = Instant.now();
        active       = true;
        LOGGER.info("Session started at " + TIME_FMT.format(sessionStart));
    }

    /**
     * Called by {@link CameraService#stop()} or the shutdown hook.
     * Marks the session as ended <em>then</em> purges all collected data
     * so nothing lingers in memory.
     */
    public synchronized void endSession() {
        if (!active) return;
        sessionEnd = Instant.now();
        active     = false;
        LOGGER.info("Session ended at "  + TIME_FMT.format(sessionEnd)
                  + " | frames=" + totalFrames.get()
                  + " | privacyEvents=" + privacyActivations.get()
                  + " | maxFaces=" + maxFacesSeen.get());
        clearData();
    }

    /**
     * Records one frame's detection result.
     * Called from the camera background thread — all state updates use
     * thread-safe atomics or are guarded by the snapshot list lock.
     *
     * @param faceCount number of faces detected in this frame.
     */
    public void recordSnapshot(int faceCount) {
        totalFrames.incrementAndGet();

        if (faceCount > 1) privacyActivations.incrementAndGet();

        // Update running maximum (lock-free CAS loop)
        int prev;
        do {
            prev = maxFacesSeen.get();
            if (faceCount <= prev) break;
        } while (!maxFacesSeen.compareAndSet(prev, faceCount));

        // Append snapshot (cap list size to avoid unbounded growth)
        synchronized (snapshots) {
            if (snapshots.size() < MAX_SNAPSHOTS) {
                snapshots.add(new FaceSnapshot(Instant.now(), faceCount));
            }
        }
    }

    // ── Accessors (read-only views) ────────────────────────────────────────

    public boolean isActive()            { return active; }
    public int getTotalFrames()          { return totalFrames.get(); }
    public int getPrivacyActivations()   { return privacyActivations.get(); }
    public int getMaxFacesSeen()         { return maxFacesSeen.get(); }
    public Instant getSessionStart()     { return sessionStart; }

    /** Returns an unmodifiable snapshot of the face-count history. */
    public List<FaceSnapshot> getSnapshots() {
        synchronized (snapshots) {
            return Collections.unmodifiableList(new ArrayList<>(snapshots));
        }
    }

    /** Human-readable session summary string. */
    public String getSummary() {
        if (sessionStart == null) return "No active session.";
        return String.format(
            "Session started: %s | Frames processed: %d | "
          + "Privacy activations: %d | Max faces seen: %d",
            TIME_FMT.format(sessionStart),
            totalFrames.get(),
            privacyActivations.get(),
            maxFacesSeen.get()
        );
    }

    // ── Private ────────────────────────────────────────────────────────────

    private void clearData() {
        synchronized (snapshots) { snapshots.clear(); }
        totalFrames.set(0);
        privacyActivations.set(0);
        maxFacesSeen.set(0);
        LOGGER.fine("Session data cleared from memory.");
    }

    // ── Nested value type ──────────────────────────────────────────────────

    /**
     * One per-frame snapshot: timestamp + face count.
     * Stored in RAM only; never persisted.
     */
    public static final class FaceSnapshot {
        public final Instant timestamp;
        public final int     faceCount;

        FaceSnapshot(Instant timestamp, int faceCount) {
            this.timestamp = timestamp;
            this.faceCount = faceCount;
        }
    }
}
