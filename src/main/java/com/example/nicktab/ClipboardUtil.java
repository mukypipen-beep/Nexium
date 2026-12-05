package com.example.nicktab;

import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

public final class ClipboardUtil {
    private ClipboardUtil() {
    }

    public static boolean copyFile(Path file) {
        if (file == null || !file.toFile().isFile()) {
            return false;
        }

        try {
            Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new FilePayload(file.toFile()), null);
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy screenshot file: " + error);
            return false;
        }
    }

    public static boolean copyText(String text) {
        try {
            Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new StringSelection(text), null);
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy text: " + error);
            return false;
        }
    }

    // Keeps text available while exposing the screenshot as an actual image,
    // rather than as a file-list entry that Discord may ignore.
    public static boolean copyTextAndFile(String text, Path file) {
        if (file == null || !file.toFile().isFile()) {
            return copyText(text);
        }

        try {
            BufferedImage image = ImageIO.read(file.toFile());
            if (image == null) {
                return copyText(text);
            }

            Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new ImageAndTextPayload(image, text), null);
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy screenshot image: " + error);
            return copyText(text);
        }
    }

    private static final class FilePayload implements Transferable {
        private final List<File> files;

        private FilePayload(File file) {
            this.files = List.of(file);
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.javaFileListFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.javaFileListFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor)
                throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return files;
        }
    }

    private static final class ImageAndTextPayload implements Transferable {
        private final Image image;
        private final String text;

        private ImageAndTextPayload(Image image, String text) {
            this.image = image;
            this.text = text;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor, DataFlavor.stringFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor)
                    || (DataFlavor.stringFlavor.equals(flavor) && text != null);
        }

        @Override
        public Object getTransferData(DataFlavor flavor)
                throws UnsupportedFlavorException, IOException {
            if (DataFlavor.imageFlavor.equals(flavor)) {
                return image;
            }
            if (DataFlavor.stringFlavor.equals(flavor) && text != null) {
                return text;
            }
            throw new UnsupportedFlavorException(flavor);
        }
    }
}
