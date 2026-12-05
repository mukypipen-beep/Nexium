package com.example.nicktab;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;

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
            System.err.println("[NickTab] Could not copy screenshot: " + error);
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
            System.err.println("[NickTab] Could not copy text: " + error);
            return false;
        }
    }

    // Compatibility with ScreenshotsScreen and older calls.
    public static boolean copyTextAndFile(String text, Path file) {
        if (text == null) {
            return copyFile(file);
        }

        try {
            List<File> files = new ArrayList<>();
            if (file != null) {
                files.add(file.toFile());
            }

            Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new CombinedPayload(text, files), null);
            return true;
        } catch (Throwable error) {
            System.err.println("[NickTab] Could not copy text and file: " + error);
            return false;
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

    private static final class CombinedPayload implements Transferable {
        private final String text;
        private final List<File> files;

        private CombinedPayload(String text, List<File> files) {
            this.text = text;
            this.files = files;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            if (files.isEmpty()) {
                return new DataFlavor[]{DataFlavor.stringFlavor};
            }
            return new DataFlavor[]{
                    DataFlavor.javaFileListFlavor,
                    DataFlavor.stringFlavor
            };
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return (DataFlavor.javaFileListFlavor.equals(flavor) && !files.isEmpty())
                    || (DataFlavor.stringFlavor.equals(flavor) && text != null);
        }

        @Override
        public Object getTransferData(DataFlavor flavor)
                throws UnsupportedFlavorException {
            if (DataFlavor.javaFileListFlavor.equals(flavor) && !files.isEmpty()) {
                return files;
            }
            if (DataFlavor.stringFlavor.equals(flavor) && text != null) {
                return text;
            }
            throw new UnsupportedFlavorException(flavor);
        }
    }
}