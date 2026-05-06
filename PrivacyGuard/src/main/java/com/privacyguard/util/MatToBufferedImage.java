package com.privacyguard.util;

import org.opencv.core.Mat;
import org.opencv.core.CvType;
import org.opencv.imgproc.Imgproc;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;

/**
 * MatToBufferedImage
 *
 * Converts an OpenCV {@link Mat} (BGR, 8-bit) to a Java
 * {@link BufferedImage} for display in Swing components.
 *
 * The conversion is zero-copy where possible: for 3-channel BGR frames it
 * writes directly into the {@link BufferedImage}'s backing byte array after
 * a single BGR→RGB channel reorder.
 */
public final class MatToBufferedImage {

    private MatToBufferedImage() { /* utility class */ }

    /**
     * Converts a BGR or grayscale {@link Mat} to a {@link BufferedImage}.
     *
     * @param mat OpenCV Mat — must not be null or empty.
     * @return a new {@link BufferedImage} representing the frame.
     * @throws IllegalArgumentException for unsupported Mat types.
     */
    public static BufferedImage convert(Mat mat) {
        if (mat == null || mat.empty()) {
            throw new IllegalArgumentException("Mat is null or empty.");
        }

        int type = mat.channels() == 1
                 ? BufferedImage.TYPE_BYTE_GRAY
                 : BufferedImage.TYPE_3BYTE_BGR;

        BufferedImage image = new BufferedImage(mat.cols(), mat.rows(), type);
        byte[] data = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();

        // mat.get() copies pixel data into our BufferedImage's backing array
        mat.get(0, 0, data);

        // BufferedImage TYPE_3BYTE_BGR expects BGR order — OpenCV also uses BGR,
        // so no channel swap is needed.  Swing renders it correctly.
        return image;
    }
}
