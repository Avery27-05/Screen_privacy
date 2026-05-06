package com.privacyguard.core;

import org.opencv.core.Mat;

/**
 * FrameResult
 *
 * Immutable value object that bundles one camera frame with its detection
 * outcome.  Passed from {@link CameraService} to registered UI listeners.
 *
 * <p><strong>Memory note:</strong> {@code frame} is a cloned {@link Mat}.
 * The UI layer is responsible for calling {@link Mat#release()} after it has
 * converted the Mat to a {@link java.awt.image.BufferedImage}.
 */
public final class FrameResult {

    /** The raw BGR frame captured from the webcam (already cloned). */
    private final Mat     frame;
    /** Number of faces detected in this frame. */
    private final int     faceCount;
    /**
     * {@code true} when the UI should display a privacy screen instead of
     * the live feed (i.e. when {@code faceCount > 1}).
     */
    private final boolean privacyScreenActive;

    public FrameResult(Mat frame, int faceCount, boolean privacyScreenActive) {
        this.frame               = frame;
        this.faceCount           = faceCount;
        this.privacyScreenActive = privacyScreenActive;
    }

    public Mat     getFrame()               { return frame; }
    public int     getFaceCount()           { return faceCount; }
    public boolean isPrivacyScreenActive()  { return privacyScreenActive; }
}
