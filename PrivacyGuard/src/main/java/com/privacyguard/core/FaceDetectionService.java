package com.privacyguard.core;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;

import java.io.*;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * FaceDetectionService
 *
 * Uses OpenCV's built-in Haar Cascade classifier
 * ({@code haarcascade_frontalface_default.xml}) to detect faces in a BGR
 * {@link Mat} frame.  The cascade XML ships inside the OpenCV JAR and is
 * extracted to a temp file on first use so that the {@link CascadeClassifier}
 * can load it via a filesystem path.
 *
 * <p>Detection is intentionally kept conservative (no deep-learning backend)
 * so the application is fully self-contained and requires no internet access
 * or GPU.
 *
 * <h3>Threading</h3>
 * {@link #detectFaces(Mat)} is called from a single background thread
 * ({@code CameraService}) so no synchronisation is needed around the
 * classifier itself.  The pre-allocated working matrices are reused across
 * calls to avoid GC pressure.
 */
public class FaceDetectionService {

    private static final Logger LOGGER = Logger.getLogger(FaceDetectionService.class.getName());

    // ── Cascade file ───────────────────────────────────────────────────────
    /**
     * Path inside the OpenCV JAR where the frontal-face cascade lives.
     * OpenCV 4.x ships this under {@code haarcascades/}.
     */
    private static final String CASCADE_RESOURCE =
            "haarcascades/haarcascade_frontalface_default.xml";

    /**
     * Fallback: if the JAR resource is missing the user can place the XML
     * in the working directory with this name.
     */
    private static final String CASCADE_FALLBACK_FILENAME =
            "haarcascade_frontalface_default.xml";

    // ── Detection tuning ───────────────────────────────────────────────────
    /** Scale factor for each image pyramid level (1.1 = 10 % reduction). */
    private static final double SCALE_FACTOR   = 1.1;
    /**
     * Minimum neighbour rectangles that must agree before a region is
     * counted as a face.  Higher = fewer false positives.
     */
    private static final int    MIN_NEIGHBOURS  = 4;
    /** Minimum pixel size of a detectable face (width & height). */
    private static final int    MIN_FACE_PX     = 60;

    // ── State ──────────────────────────────────────────────────────────────
    private final CascadeClassifier classifier;
    /** Grayscale working buffer — reused to avoid per-frame allocation. */
    private final Mat grayBuffer = new Mat();

    // ── Constructor ────────────────────────────────────────────────────────

    public FaceDetectionService() {
        String cascadePath = resolveCascadePath();
        classifier = new CascadeClassifier(cascadePath);
        if (classifier.empty()) {
            throw new RuntimeException(
                "Haar cascade classifier failed to load from: " + cascadePath + "\n"
              + "Ensure the OpenCV JAR contains haarcascades/ resources, or place\n"
              + CASCADE_FALLBACK_FILENAME + " in the working directory."
            );
        }
        LOGGER.info("Haar cascade loaded from: " + cascadePath);
    }

    // ── Public API ─────────────────────────────────────────────────────────

    /**
     * Detects faces in the supplied BGR frame.
     *
     * @param frame BGR {@link Mat} captured from the webcam.
     * @return number of faces detected (0 if none or on error).
     */
    public int detectFaces(Mat frame) {
        if (frame == null || frame.empty()) return 0;
        try {
            // Convert to grayscale (faster detection, less noise)
            Imgproc.cvtColor(frame, grayBuffer, Imgproc.COLOR_BGR2GRAY);
            // Equalise histogram to improve detection under varying lighting
            Imgproc.equalizeHist(grayBuffer, grayBuffer);

            MatOfRect faces = new MatOfRect();
            classifier.detectMultiScale(
                    grayBuffer,
                    faces,
                    SCALE_FACTOR,
                    MIN_NEIGHBOURS,
                    0,
                    new Size(MIN_FACE_PX, MIN_FACE_PX),
                    new Size()   // no upper bound
            );

            int count = (int) faces.total();
            faces.release();
            return count;

        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Exception during face detection", e);
            return 0;
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────

    /**
     * Tries to resolve the cascade XML path in this order:
     * <ol>
     *   <li>Extract from the OpenCV JAR resource onto a temp file.</li>
     *   <li>Load from the working directory (manual placement).</li>
     * </ol>
     */
    private static String resolveCascadePath() {
        // 1. Try JAR resource
        try {
            InputStream in = FaceDetectionService.class
                    .getClassLoader()
                    .getResourceAsStream(CASCADE_RESOURCE);
            if (in != null) {
                Path tmp = Files.createTempFile("haarcascade_frontal_", ".xml");
                tmp.toFile().deleteOnExit();
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                in.close();
                LOGGER.fine("Extracted cascade from JAR to temp: " + tmp);
                return tmp.toAbsolutePath().toString();
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not extract cascade from JAR resource", e);
        }

        // 2. Fallback: working directory
        File fallback = new File(CASCADE_FALLBACK_FILENAME);
        if (fallback.exists()) {
            LOGGER.info("Using cascade from working directory: " + fallback.getAbsolutePath());
            return fallback.getAbsolutePath();
        }

        // 3. Common OpenCV installation paths (Linux / macOS / Windows)
        String[] commonPaths = {
            "/usr/share/opencv4/haarcascades/haarcascade_frontalface_default.xml",
            "/usr/share/opencv/haarcascades/haarcascade_frontalface_default.xml",
            "/usr/local/share/opencv4/haarcascades/haarcascade_frontalface_default.xml",
            "C:\\opencv\\build\\etc\\haarcascades\\haarcascade_frontalface_default.xml"
        };
        for (String path : commonPaths) {
            if (new File(path).exists()) {
                LOGGER.info("Found system cascade at: " + path);
                return path;
            }
        }

        throw new RuntimeException(
            "Cannot locate haarcascade_frontalface_default.xml.\n"
          + "Either use an OpenCV JAR that bundles haarcascades/, or copy the file\n"
          + "into the working directory as '" + CASCADE_FALLBACK_FILENAME + "'."
        );
    }
}
