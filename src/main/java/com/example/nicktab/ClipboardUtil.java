package com.example.nicktab;

import java.awt.Image;
import net.minecraft.client.Minecraft;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;

public final class ClipboardUtil {
    private ClipboardUtil() {
    }

    public static boolean copyText(String text) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null || minecraft.keyboardHandler == null) {
                return false;
            }

            minecraft.keyboardHandler.setClipboard(text == null ? "" : text);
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
        if (file == null || !file.toFile().isFile()) {
            return false;
        }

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
