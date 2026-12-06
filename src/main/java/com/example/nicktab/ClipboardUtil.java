package com.example.nicktab;

import java.awt.Color;
import java.awt.EventQueue;
import java.awt.Graphics2D;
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
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

public final class ClipboardUtil {
    private static volatile boolean clipboardErrorLogged;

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

            // Windows clipboard image transfer is more reliable with an opaque RGB bitmap.
            BufferedImage clipboardImage = new BufferedImage(
                    image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = clipboardImage.createGraphics();
            try {
                graphics.setColor(Color.BLACK);
                graphics.fillRect(0, 0, clipboardImage.getWidth(), clipboardImage.getHeight());
                graphics.drawImage(image, 0, 0, null);
            } finally {
                graphics.dispose();
            }

            Runnable setClipboard = () -> Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new ImagePayload(clipboardImage), null);

            // Perform AWT clipboard operations on its event-dispatch thread.
            if (EventQueue.isDispatchThread()) {
                setClipboard.run();
            } else {
                AtomicReference<Throwable> failure = new AtomicReference<>();
                try {
                    EventQueue.invokeAndWait(() -> {
                        try {
                            setClipboard.run();
                        } catch (Throwable error) {
                            failure.set(error);
                        }
                    });
                } catch (InvocationTargetException error) {
                    failure.set(error.getCause() == null ? error : error.getCause());
                }
                if (failure.get() != null) {
                    throw new IllegalStateException("AWT clipboard rejected the image", failure.get());
                }
            }
            clipboardErrorLogged = false;
            return true;
        } catch (Throwable error) {
            if (!clipboardErrorLogged) {
                clipboardErrorLogged = true;
                System.err.println("[Nexium] Could not copy screenshot image; full cause:");
                error.printStackTrace(System.err);
            }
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
