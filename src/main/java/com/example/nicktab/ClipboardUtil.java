package com.example.nicktab;

import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.Function;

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
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.List;
import javax.imageio.ImageIO;

public final class ClipboardUtil {
    private static volatile boolean clipboardErrorLogged;

    private static final int CF_DIB = 8;
    private static final int CF_UNICODETEXT = 13;
    private static final int GMEM_MOVEABLE = 0x0002;
    private static final int BI_RGB = 0;

    private ClipboardUtil() {
    }

    public static boolean copyText(String text) {
        String value = text == null ? "" : text;
        try {
            if (isWindows()) {
                copyWindowsText(value);
            } else {
                Toolkit.getDefaultToolkit()
                        .getSystemClipboard()
                        .setContents(new StringSelection(value), null);
            }
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy text: " + error);
            error.printStackTrace(System.err);
            return false;
        }
    }

    /**
     * Publishes Unicode text directly through the Windows clipboard API.
     * Avoids AWT's system clipboard, which can be unavailable in Minecraft's
     * headless/GLFW runtime and otherwise leaves the previous text intact.
     */
    private static void copyWindowsText(String text) throws Exception {
        byte[] payload = (text + "\0").getBytes(StandardCharsets.UTF_16LE);
        NativeLibrary user32 = NativeLibrary.getInstance("user32");
        NativeLibrary kernel32 = NativeLibrary.getInstance("kernel32");
        Function openClipboard = user32.getFunction("OpenClipboard");
        Function emptyClipboard = user32.getFunction("EmptyClipboard");
        Function setClipboardData = user32.getFunction("SetClipboardData");
        Function closeClipboard = user32.getFunction("CloseClipboard");
        Function globalAlloc = kernel32.getFunction("GlobalAlloc");
        Function globalLock = kernel32.getFunction("GlobalLock");
        Function globalUnlock = kernel32.getFunction("GlobalUnlock");
        Function globalFree = kernel32.getFunction("GlobalFree");

        boolean opened = false;
        boolean transferred = false;
        Pointer memory = Pointer.NULL;
        try {
            for (int attempt = 0; attempt < 40; attempt++) {
                if (openClipboard.invokeInt(new Object[]{Pointer.NULL}) != 0) {
                    opened = true;
                    break;
                }
                Thread.sleep(50L);
            }
            if (!opened) {
                throw new IllegalStateException("OpenClipboard failed (Win32 error " + Native.getLastError() + ")");
            }
            if (emptyClipboard.invokeInt(new Object[0]) == 0) {
                throw new IllegalStateException("EmptyClipboard failed (Win32 error " + Native.getLastError() + ")");
            }

            memory = globalAlloc.invokePointer(new Object[]{GMEM_MOVEABLE, (long) payload.length});
            if (memory == null || Pointer.nativeValue(memory) == 0L) {
                throw new IllegalStateException("GlobalAlloc failed (Win32 error " + Native.getLastError() + ")");
            }
            Pointer locked = globalLock.invokePointer(new Object[]{memory});
            if (locked == null || Pointer.nativeValue(locked) == 0L) {
                throw new IllegalStateException("GlobalLock failed (Win32 error " + Native.getLastError() + ")");
            }
            locked.write(0L, payload, 0, payload.length);
            globalUnlock.invokeInt(new Object[]{memory});

            Pointer result = setClipboardData.invokePointer(new Object[]{CF_UNICODETEXT, memory});
            if (result == null || Pointer.nativeValue(result) == 0L) {
                throw new IllegalStateException("SetClipboardData(CF_UNICODETEXT) failed (Win32 error "
                        + Native.getLastError() + ")");
            }
            transferred = true;
        } finally {
            if (opened) {
                closeClipboard.invokeInt(new Object[0]);
            }
            if (memory != null && Pointer.nativeValue(memory) != 0L && !transferred) {
                globalFree.invokePointer(new Object[]{memory});
            }
        }
    }

    /** Places a file on the system clipboard so it can be pasted as a file attachment. */
    public static boolean copyFile(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return false;
        }
        try {
            if (isWindows()) {
                copyWindowsFile(path.toAbsolutePath().normalize());
            } else {
                File file = path.toAbsolutePath().normalize().toFile();
                Transferable transferable = new Transferable() {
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
                            throws UnsupportedFlavorException, IOException {
                        if (!isDataFlavorSupported(flavor)) {
                            throw new UnsupportedFlavorException(flavor);
                        }
                        return List.of(file);
                    }
                };
                Runnable setClipboard = () -> Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(transferable, null);
                if (EventQueue.isDispatchThread()) {
                    setClipboard.run();
                } else {
                    AtomicReference<Throwable> failure = new AtomicReference<>();
                    EventQueue.invokeAndWait(() -> {
                        try {
                            setClipboard.run();
                        } catch (Throwable error) {
                            failure.set(error);
                        }
                    });
                    if (failure.get() != null) {
                        throw new IllegalStateException("AWT clipboard rejected the file", failure.get());
                    }
                }
            }
            return true;
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not copy file: " + error);
            error.printStackTrace(System.err);
            return false;
        }
    }

    /**
     * Publishes a Windows CF_HDROP file list directly, without using AWT.
     * This works in Minecraft's headless AWT configuration and supports Ctrl+V file paste.
     */
    private static void copyWindowsFile(Path path) throws Exception {
        byte[] pathBytes = (path.toString() + "\0\0").getBytes(StandardCharsets.UTF_16LE);
        ByteBuffer dropFiles = ByteBuffer.allocate(20 + pathBytes.length).order(ByteOrder.LITTLE_ENDIAN);
        dropFiles.putInt(20); // DROPFILES.pFiles: offset of the file list.
        dropFiles.putInt(0);  // pt.x
        dropFiles.putInt(0);  // pt.y
        dropFiles.putInt(0);  // fNC
        dropFiles.putInt(1);  // fWide: UTF-16 file names.
        dropFiles.put(pathBytes);
        byte[] payload = dropFiles.array();

        NativeLibrary user32 = NativeLibrary.getInstance("user32");
        NativeLibrary kernel32 = NativeLibrary.getInstance("kernel32");
        Function openClipboard = user32.getFunction("OpenClipboard");
        Function emptyClipboard = user32.getFunction("EmptyClipboard");
        Function setClipboardData = user32.getFunction("SetClipboardData");
        Function closeClipboard = user32.getFunction("CloseClipboard");
        Function globalAlloc = kernel32.getFunction("GlobalAlloc");
        Function globalLock = kernel32.getFunction("GlobalLock");
        Function globalUnlock = kernel32.getFunction("GlobalUnlock");
        Function globalFree = kernel32.getFunction("GlobalFree");

        boolean opened = false;
        boolean transferred = false;
        Pointer memory = Pointer.NULL;
        try {
            for (int attempt = 0; attempt < 20; attempt++) {
                if (openClipboard.invokeInt(new Object[]{Pointer.NULL}) != 0) {
                    opened = true;
                    break;
                }
                Thread.sleep(50L);
            }
            if (!opened) {
                throw new IllegalStateException("OpenClipboard failed (Win32 error " + Native.getLastError() + ")");
            }
            if (emptyClipboard.invokeInt(new Object[0]) == 0) {
                throw new IllegalStateException("EmptyClipboard failed (Win32 error " + Native.getLastError() + ")");
            }

            memory = globalAlloc.invokePointer(new Object[]{GMEM_MOVEABLE, (long) payload.length});
            if (memory == null || Pointer.nativeValue(memory) == 0L) {
                throw new IllegalStateException("GlobalAlloc failed (Win32 error " + Native.getLastError() + ")");
            }
            Pointer locked = globalLock.invokePointer(new Object[]{memory});
            if (locked == null || Pointer.nativeValue(locked) == 0L) {
                throw new IllegalStateException("GlobalLock failed (Win32 error " + Native.getLastError() + ")");
            }
            locked.write(0L, payload, 0, payload.length);
            globalUnlock.invokeInt(new Object[]{memory});

            Pointer result = setClipboardData.invokePointer(new Object[]{15, memory}); // CF_HDROP
            if (result == null || Pointer.nativeValue(result) == 0L) {
                throw new IllegalStateException("SetClipboardData(CF_HDROP) failed (Win32 error "
                        + Native.getLastError() + ")");
            }
            transferred = true; // Windows owns the HGLOBAL now.
        } finally {
            if (opened) {
                closeClipboard.invokeInt(new Object[0]);
            }
            if (memory != null && Pointer.nativeValue(memory) != 0L && !transferred) {
                globalFree.invokePointer(new Object[]{memory});
            }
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

            if (isWindows()) {
                copyWindowsDib(clipboardImage);
            } else {
                copyAwtImage(clipboardImage);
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

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
    }

    /**
     * Writes a CF_DIB bitmap directly to the Windows clipboard. This avoids AWT's
     * image Transferable implementation, which can be rejected by some Windows setups.
     */
    private static void copyWindowsDib(BufferedImage image) throws Exception {
        byte[] dib = createDib(image);
        NativeLibrary user32 = NativeLibrary.getInstance("user32");
        NativeLibrary kernel32 = NativeLibrary.getInstance("kernel32");

        Function openClipboard = user32.getFunction("OpenClipboard");
        Function emptyClipboard = user32.getFunction("EmptyClipboard");
        Function setClipboardData = user32.getFunction("SetClipboardData");
        Function closeClipboard = user32.getFunction("CloseClipboard");
        Function globalAlloc = kernel32.getFunction("GlobalAlloc");
        Function globalLock = kernel32.getFunction("GlobalLock");
        Function globalUnlock = kernel32.getFunction("GlobalUnlock");
        Function globalFree = kernel32.getFunction("GlobalFree");

        boolean opened = false;
        Pointer memory = Pointer.NULL;
        boolean transferred = false;
        try {
            // Other applications may briefly own the clipboard; wait for it to open.
            for (int attempt = 0; attempt < 20; attempt++) {
                if (openClipboard.invokeInt(new Object[]{Pointer.NULL}) != 0) {
                    opened = true;
                    break;
                }
                Thread.sleep(50L);
            }
            if (!opened) {
                throw new IllegalStateException("Windows OpenClipboard failed (error "
                        + Native.getLastError() + ")");
            }

            if (emptyClipboard.invokeInt(new Object[0]) == 0) {
                throw new IllegalStateException("Windows EmptyClipboard failed (error "
                        + Native.getLastError() + ")");
            }

            memory = globalAlloc.invokePointer(new Object[]{GMEM_MOVEABLE, (long) dib.length});
            if (memory == null || Pointer.nativeValue(memory) == 0L) {
                throw new IllegalStateException("Windows GlobalAlloc failed (error "
                        + Native.getLastError() + ")");
            }

            Pointer locked = globalLock.invokePointer(new Object[]{memory});
            if (locked == null || Pointer.nativeValue(locked) == 0L) {
                throw new IllegalStateException("Windows GlobalLock failed (error "
                        + Native.getLastError() + ")");
            }
            locked.write(0L, dib, 0, dib.length);
            globalUnlock.invokeInt(new Object[]{memory});

            Pointer result = setClipboardData.invokePointer(new Object[]{CF_DIB, memory});
            if (result == null || Pointer.nativeValue(result) == 0L) {
                throw new IllegalStateException("Windows SetClipboardData(CF_DIB) failed (error "
                        + Native.getLastError() + ")");
            }
            // Windows owns the HGLOBAL after SetClipboardData succeeds.
            transferred = true;
        } finally {
            if (opened) {
                closeClipboard.invokeInt(new Object[0]);
            }
            if (memory != null && Pointer.nativeValue(memory) != 0L && !transferred) {
                globalFree.invokePointer(new Object[]{memory});
            }
        }
    }

    private static byte[] createDib(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int stride = (width * 3 + 3) & ~3;
        ByteBuffer buffer = ByteBuffer.allocate(40 + stride * height).order(ByteOrder.LITTLE_ENDIAN);

        // BITMAPINFOHEADER
        buffer.putInt(40);
        buffer.putInt(width);
        buffer.putInt(height); // Positive height means bottom-up pixel rows.
        buffer.putShort((short) 1);
        buffer.putShort((short) 24);
        buffer.putInt(BI_RGB);
        buffer.putInt(stride * height);
        buffer.putInt(0);
        buffer.putInt(0);
        buffer.putInt(0);
        buffer.putInt(0);

        byte[] row = new byte[stride];
        for (int y = height - 1; y >= 0; y--) {
            java.util.Arrays.fill(row, (byte) 0);
            for (int x = 0; x < width; x++) {
                int rgb = image.getRGB(x, y);
                int offset = x * 3;
                row[offset] = (byte) rgb;
                row[offset + 1] = (byte) (rgb >>> 8);
                row[offset + 2] = (byte) (rgb >>> 16);
            }
            buffer.put(row);
        }
        return buffer.array();
    }

    private static void copyAwtImage(BufferedImage image) throws Exception {
        Runnable setClipboard = () -> Toolkit.getDefaultToolkit()
                .getSystemClipboard()
                .setContents(new ImagePayload(image), null);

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
