package com.privacyguard.core;

import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * CameraService
 *
 * Owns the OpenCV {@link VideoCapture} instance. Runs a background scheduled
 * executor that grabs frames at a configurable FPS, feeds each frame to
 * {@link FaceDetectionService}, and notifies registered listeners with the
 * detection result.
 *
 * <p>Lifecycle: {@code start()} → frame loop → {@code stop()}.
 * Safe to call {@code stop()} multiple times.
 */
public class CameraService {

    private static final Logger LOGGER = Logger.getLogger(CameraService.class.getName());

    // ── Configuration ──────────────────────────────────────────────────────
    /** Target frame capture rate. 15 fps is sufficient for face detection. */
    private static final int TARGET_FPS = 15;
    /** Camera device index (0 = default built-in/USB webcam). */
    private static final int CAMERA_INDEX = 0;
    /** Frame width hint sent to the driver. */
    private static final int FRAME_WIDTH  = 640;
    /** Frame height hint sent to the driver. */
    private static final int FRAME_HEIGHT = 480;

    // ── Dependencies ───────────────────────────────────────────────────────
    private final FaceDetectionService faceDetectionService;
    private final SessionManager       sessionManager;

    // ── State ──────────────────────────────────────────────────────────────
    private VideoCapture              capture;
    private ScheduledExecutorService  executor;
    private final AtomicBoolean       running = new AtomicBoolean(false);

    /** Listeners receive a {@link FrameResult} after each detection cycle. */
    private final List<Consumer<FrameResult>> listeners = new ArrayList<>();

    // ── Constructor ────────────────────────────────────────────────────────

    public CameraService(FaceDetectionService faceDetectionService,
                         SessionManager sessionManager) {
        this.faceDetectionService = faceDetectionService;
        this.sessionManager       = sessionManager;
    }

    // ── Public API ─────────────────────────────────────────────────────────

    /**
     * Opens the webcam and starts the frame-capture loop.
     *
     * @throws IllegalStateException if the camera cannot be opened.
     */
    public synchronized void start() {
        if (running.get()) return;

        capture = new VideoCapture();
        capture.open(CAMERA_INDEX);

        if (!capture.isOpened()) {
            throw new IllegalStateException(
                "Cannot open webcam (device index " + CAMERA_INDEX + "). "
              + "Make sure a camera is connected and not in use by another application."
            );
        }

        // Suggest resolution — the driver may ignore this
        capture.set(Videoio.CAP_PROP_FRAME_WIDTH,  FRAME_WIDTH);
        capture.set(Videoio.CAP_PROP_FRAME_HEIGHT, FRAME_HEIGHT);

        sessionManager.startSession();
        running.set(true);

        long periodMs = 1000L / TARGET_FPS;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "PrivacyGuard-CameraLoop");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleAtFixedRate(this::captureAndDetect, 0, periodMs, TimeUnit.MILLISECONDS);
        LOGGER.info("Camera started at ~" + TARGET_FPS + " fps.");
    }

    /**
     * Stops the frame loop and releases the camera device.
     * Safe to call from any thread.
     */
    public synchronized void stop() {
        if (!running.getAndSet(false)) return;

        if (executor != null) {
            executor.shutdownNow();
            try { executor.awaitTermination(2, TimeUnit.SECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        if (capture != null && capture.isOpened()) {
            capture.release();
        }
        sessionManager.endSession();
        LOGGER.info("Camera stopped and released.");
    }

    /** @return {@code true} if the capture loop is currently active. */
    public boolean isRunning() { return running.get(); }

    /**
     * Registers a listener that will be called on every processed frame.
     * Callbacks are executed on the camera thread — update Swing components
     * via {@code SwingUtilities.invokeLater}.
     */
    public void addFrameListener(Consumer<FrameResult> listener) {
        listeners.add(listener);
    }

    // ── Private ────────────────────────────────────────────────────────────

    private void captureAndDetect() {
        if (!running.get()) return;
        Mat frame = new Mat();
        try {
            if (!capture.read(frame) || frame.empty()) {
                LOGGER.warning("Empty frame received from camera.");
                return;
            }

            int faceCount = faceDetectionService.detectFaces(frame);
            boolean shouldBlur = faceCount > 1;

            // Record the snapshot in the in-memory session log
            sessionManager.recordSnapshot(faceCount);

            FrameResult result = new FrameResult(frame.clone(), faceCount, shouldBlur);
            for (Consumer<FrameResult> listener : listeners) {
                listener.accept(result);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Error during frame capture/detection", e);
        } finally {
            frame.release();
        }
    }
}
