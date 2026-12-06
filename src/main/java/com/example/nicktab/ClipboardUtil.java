package com.example.nicktab;

import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import javax.imageio.ImageIO;

public final class ClipboardUtil {
    private ClipboardUtil() {
    }

    public static boolean copyText(String text) {
        try {
            Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new StringSelection(text == null ? "" : text), null);
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy text: " + error);
            return false;
        }
    }

    // Kept for the screenshot gallery, which passes null text to copy an image only.
    public static boolean copyTextAndFile(String text, Path file) {
        if (text == null || text.isEmpty()) {
            return copyImage(file);
        }
        if (!copyText(text)) {
            return false;
        }
        return file == null || copyImage(file);
    }

    public static boolean copyImage(Path file) {
        return copyImageWithRetry(file, 1, 0L);
    }

    /**
     * Waits for Minecraft to finish writing the PNG and retries if the system clipboard
     * is temporarily unavailable. Call this method off the render thread.
     */
    public static boolean copyImageWithRetry(Path file, int attempts, long delayMillis) {
        if (file == null || attempts < 1) {
            return false;
        }

        for (int attempt = 0; attempt < attempts; attempt++) {
            if (Files.isRegularFile(file)) {
                try {
                    if (Files.size(file) > 0 && copyImageOnce(file)) {
                        return true;
                    }
                } catch (IOException ignored) {
                    // The screenshot may still be getting written.
                }
            }

            if (attempt + 1 < attempts && delayMillis > 0L) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    private static boolean copyImageOnce(Path file) {
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            if (image == null) {
                return false;
            }

            Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new ImagePayload(image), null);
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy screenshot image: " + error);
            return false;
        }
    }

    private static final class ImagePayload implements Transferable {
        private final Image image;

        private ImagePayload(Image image) {
            this.image = image;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor)
                throws UnsupportedFlavorException, IOException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return image;
        }
    }
}
