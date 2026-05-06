package com.privacyguard.util;

import org.opencv.core.Core;

import java.util.logging.Logger;

/**
 * OpenCVLoader
 *
 * Centralises the native-library bootstrap so the rest of the application
 * never needs to call {@code System.loadLibrary} directly.
 *
 * <h3>Loading strategy</h3>
 * <ol>
 *   <li>Try {@link System#loadLibrary(String)} with the standard
 *       OpenCV library name ({@link Core#NATIVE_LIBRARY_NAME}).  This
 *       succeeds when {@code -Djava.library.path} includes the directory
 *       that holds {@code libopencv_java490.so} (Linux),
 *       {@code libopencv_java490.dylib} (macOS), or
 *       {@code opencv_java490.dll} (Windows).</li>
 *   <li>On failure, throw an informative {@link RuntimeException} that
 *       guides the user to the setup documentation.</li>
 * </ol>
 */
public final class OpenCVLoader {

    private static final Logger LOGGER = Logger.getLogger(OpenCVLoader.class.getName());

    private static boolean loaded = false;

    private OpenCVLoader() { /* utility class */ }

    /**
     * Loads the OpenCV native library exactly once.  Subsequent calls are
     * no-ops.
     *
     * @throws RuntimeException if the native library cannot be found.
     */
    public static synchronized void load() {
        if (loaded) return;

        try {
            System.loadLibrary(Core.NATIVE_LIBRARY_NAME);
            loaded = true;
            LOGGER.info("OpenCV native library loaded: " + Core.NATIVE_LIBRARY_NAME
                      + "  (version " + Core.VERSION + ")");
        } catch (UnsatisfiedLinkError e) {
            throw new RuntimeException(
                "Failed to load OpenCV native library '"
              + Core.NATIVE_LIBRARY_NAME + "'.\n\n"
              + "Make sure you have run scripts/setup.sh (Linux/macOS) or\n"
              + "scripts\\setup.bat (Windows) and that you are launching the\n"
              + "application with the correct -Djava.library.path.\n\n"
              + "Example:\n"
              + "  java -Djava.library.path=/path/to/opencv/native -jar PrivacyGuard.jar\n\n"
              + "Underlying error: " + e.getMessage(),
                e
            );
        }
    }
}
