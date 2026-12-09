package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** Lightweight, silent in-mod playback using FFmpeg-decoded PNG frames. */
public final class RecorderPlayerScreen extends Screen {
    private static Method blit12;
    private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;

    private final Screen parent;
    private final Path video;
    private final ArrayBlockingQueue<byte[]> frames = new ArrayBlockingQueue<>(2);
    private final AtomicReference<Object> decodedFrame = new AtomicReference<>();
    private final AtomicBoolean decoding = new AtomicBoolean();
    private final ExecutorService decoder = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "nexium-video-preview-decoder");
        thread.setDaemon(true);
        return thread;
    });

    private int px, py, pw, ph, videoX, videoY, videoW, videoH;
    private volatile int generation;
    private volatile Process process;
    private volatile boolean finished;
    private volatile String error = "";
    private boolean paused;
    private boolean disposed;
    private long positionBaseMillis;
    private long positionStartedNanos;
    private Object texture;
    private Object texturePixels;
    private Identifier textureId;
    private int textureWidth, textureHeight;
    private Method setPixelsMethod, uploadMethod;

    public RecorderPlayerScreen(Screen parent, Path video) {
        super(Component.literal("Nexium - Видеозапись"));
        this.parent = parent;
        this.video = video;
    }

    @Override
    protected void init() {
        pw = Math.min(1000, Math.max(320, width - 30));
        ph = Math.min(700, Math.max(260, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        videoX = px + 18;
        videoY = py + 48;
        videoW = pw - 36;
        videoH = ph - 96;
        rebuildButtons();
        if (process == null && !paused && !finished && error.isEmpty()) startDecoderAt(0L);
    }

    private void rebuildButtons() {
        clearWidgets();
        int gap = 8;
        int controlWidth = 220;
        int startX = px + (pw - controlWidth) / 2;
        int y = py + ph - 34;
        addRenderableWidget(Button.builder(Component.literal("−5 сек"), b -> seek(-5_000L))
                .bounds(startX, y, 54, 20).build());
        String toggle = finished ? "Сначала" : paused ? "Продолжить" : "Пауза";
        addRenderableWidget(Button.builder(Component.literal(toggle), b -> {
            if (finished) startDecoderAt(0L);
            else if (paused) startDecoderAt(positionBaseMillis);
            else pausePlayback();
            rebuildButtons();
        }).bounds(startX + 54 + gap, y, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+5 сек"), b -> seek(5_000L))
                .bounds(startX + 54 + gap + 96 + gap, y, 54, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> closeViewer())
                .bounds(px + pw - 86, py + 14, 68, 18).build());
    }

    private void startDecoderAt(long requestedMillis) {
        stopDecoder();
        frames.clear();
        paused = false;
        long duration = RecorderService.durationMillis(video);
        positionBaseMillis = Math.max(0L, duration > 0L ? Math.min(requestedMillis, Math.max(0L, duration - 250L)) : requestedMillis);
        positionStartedNanos = System.nanoTime();
        finished = false;
        error = "";
        int currentGeneration = ++generation;
        try {
            double seekSeconds = positionBaseMillis / 1000.0;
            List<String> command = List.of(
                    RecorderService.ffmpegExecutable().toString(), "-hide_banner", "-loglevel", "error",
                    "-threads", "1", "-re", "-ss", String.format(java.util.Locale.ROOT, "%.3f", seekSeconds),
                    "-i", video.toAbsolutePath().toString(), "-map", "0:v:0", "-an",
                    "-vf", "fps=20,scale=960:540:force_original_aspect_ratio=decrease",
                    "-f", "image2pipe", "-vcodec", "png", "-compression_level", "1", "pipe:1");
            Process active = new ProcessBuilder(command)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            process = active;
            Thread reader = new Thread(() -> readFrames(active, currentGeneration), "nexium-video-preview-frames");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception failure) {
            error = "Не удалось запустить просмотр: " + failure.getClass().getSimpleName();
            finished = true;
            rebuildButtons();
        }
    }

    private void readFrames(Process active, int run) {
        try (InputStream input = new BufferedInputStream(active.getInputStream(), 64 * 1024)) {
            ByteArrayOutputStream frame = null;
            long signatureWindow = 0L;
            int headerBytes = 0;
            long chunkLength = 0L;
            int chunkType = 0;
            long chunkRemaining = 0L;
            boolean sawFrame = false;
            byte[] readBuffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(readBuffer)) != -1 && run == generation) {
                for (int offset = 0; offset < read && run == generation; offset++) {
                int value = readBuffer[offset] & 0xFF;
                if (frame == null) {
                    signatureWindow = (signatureWindow << 8) | (value & 0xFFL);
                    if (signatureWindow == PNG_SIGNATURE) {
                        frame = new ByteArrayOutputStream(64 * 1024);
                        frame.write(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
                        headerBytes = 0;
                        chunkLength = 0L;
                        chunkType = 0;
                        chunkRemaining = 0L;
                    }
                } else {
                    frame.write(value);
                    if (headerBytes < 8) {
                        if (headerBytes < 4) chunkLength = (chunkLength << 8) | (value & 0xFFL);
                        else chunkType = (chunkType << 8) | (value & 0xFF);
                        headerBytes++;
                        if (headerBytes == 8) chunkRemaining = chunkLength + 4L;
                    } else if (--chunkRemaining == 0L) {
                        if (chunkType == 0x49454E44) {
                            frames.clear();
                            frames.offer(frame.toByteArray());
                            sawFrame = true;
                            frame = null;
                        } else {
                            headerBytes = 0;
                            chunkLength = 0L;
                            chunkType = 0;
                        }
                    }
                }
                if (frame != null && frame.size() > 16 * 1024 * 1024) {
                    frame = null;
                    error = "Кадр видео слишком большой";
                }
                }
            }
            int exit = active.waitFor();
            if (run == generation && exit != 0) error = "FFmpeg остановил просмотр";
            else if (run == generation && !sawFrame) error = "FFmpeg не вернул видеокадры";
        } catch (Exception failure) {
            if (run == generation && !paused) error = "Ошибка чтения видеокадров";
        } finally {
            if (run == generation) {
                positionBaseMillis = currentPositionMillis();
                finished = true;
                process = null;
            }
        }
    }

    private void pausePlayback() {
        positionBaseMillis = currentPositionMillis();
        paused = true;
        stopDecoder();
    }

    private void seek(long deltaMillis) {
        startDecoderAt(currentPositionMillis() + deltaMillis);
        rebuildButtons();
    }

    private long currentPositionMillis() {
        if (paused || finished || process == null) return positionBaseMillis;
        return positionBaseMillis + Math.max(0L, (System.nanoTime() - positionStartedNanos) / 1_000_000L);
    }

    private void stopDecoder() {
        generation++;
        Process active = process;
        process = null;
        if (active != null) active.destroyForcibly();
        frames.clear();
    }

    private void updateVideoTexture() {
        Object ready = decodedFrame.getAndSet(null);
        if (ready != null) uploadFrame(ready);
        byte[] bytes = frames.poll();
        if (bytes == null || !decoding.compareAndSet(false, true)) return;
        decoder.submit(() -> {
            try (ByteArrayInputStream input = new ByteArrayInputStream(bytes)) {
                Object image = Class.forName("com.mojang.blaze3d.platform.NativeImage")
                        .getMethod("read", InputStream.class).invoke(null, input);
                Object previous = decodedFrame.getAndSet(image);
                closeQuietly(previous);
            } catch (Throwable failure) {
                error = "Не удалось декодировать PNG-кадр";
            } finally {
                decoding.set(false);
            }
        });
    }

    private void uploadFrame(Object image) {
        try {
            int newWidth = (Integer) image.getClass().getMethod("getWidth").invoke(image);
            int newHeight = (Integer) image.getClass().getMethod("getHeight").invoke(image);
            if (texture == null || textureWidth != newWidth || textureHeight != newHeight) {
                releaseTexture();
                texture = createDynamicTexture(image);
                texturePixels = image;
                textureWidth = newWidth;
                textureHeight = newHeight;
                textureId = Identifier.fromNamespaceAndPath("nicktab", "recording/player/" + System.identityHashCode(this));
                registerTexture(textureId, texture);
                return;
            }
            if (setPixelsMethod == null) findTextureUpdateMethods(image.getClass());
            if (setPixelsMethod != null && uploadMethod != null) {
                setPixelsMethod.invoke(texture, image);
                uploadMethod.invoke(texture);
                texturePixels = image;
            } else {
                releaseTexture();
                texture = createDynamicTexture(image);
                texturePixels = image;
                textureId = Identifier.fromNamespaceAndPath("nicktab", "recording/player/" + System.identityHashCode(this));
                registerTexture(textureId, texture);
                setPixelsMethod = null;
                uploadMethod = null;
            }
        } catch (Throwable failure) {
            closeQuietly(image);
            error = "Не удалось показать видеокадр";
        }
    }

    private void findTextureUpdateMethods(Class<?> imageType) {
        for (Method method : texture.getClass().getMethods()) {
            if (method.getName().equals("setPixels") && method.getParameterCount() == 1
                    && method.getParameterTypes()[0].isAssignableFrom(imageType)) setPixelsMethod = method;
            if (method.getName().equals("upload") && method.getParameterCount() == 0) uploadMethod = method;
        }
    }

    private static Object createDynamicTexture(Object image) throws Exception {
        Class<?> type = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
        for (Constructor<?> constructor : type.getConstructors()) {
            Class<?>[] parameters = constructor.getParameterTypes();
            if (parameters.length == 1 && parameters[0].isAssignableFrom(image.getClass())) {
                return constructor.newInstance(image);
            }
            if (parameters.length == 2 && parameters[1].isAssignableFrom(image.getClass())) {
                if (parameters[0] == Supplier.class) return constructor.newInstance((Supplier<String>) () -> "nexium-player", image);
                if (parameters[0] == String.class) return constructor.newInstance("nexium-player", image);
            }
        }
        throw new IllegalStateException("DynamicTexture constructor unavailable");
    }

    private static void registerTexture(Identifier id, Object texture) throws Exception {
        Object manager = Minecraft.getInstance().getTextureManager();
        for (Method method : manager.getClass().getMethods()) {
            if (method.getName().equals("register") && method.getParameterCount() == 2
                    && method.getParameterTypes()[0] == Identifier.class) {
                method.invoke(manager, id, texture);
                return;
            }
        }
        throw new IllegalStateException("TextureManager.register unavailable");
    }

    private void releaseTexture() {
        if (textureId != null) {
            try {
                Object manager = Minecraft.getInstance().getTextureManager();
                for (Method method : manager.getClass().getMethods()) {
                    if (method.getName().equals("release") && method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == Identifier.class) {
                        method.invoke(manager, textureId);
                        break;
                    }
                }
            } catch (Throwable ignored) {}
        }
        textureId = null;
        texture = null;
        texturePixels = null;
        textureWidth = 0;
        textureHeight = 0;
        setPixelsMethod = null;
        uploadMethod = null;
    }

    private static void closeQuietly(Object image) {
        if (image == null) return;
        try { image.getClass().getMethod("close").invoke(image); } catch (Throwable ignored) {}
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xD9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateVideoTexture();
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM / Просмотр записи", px + 18, py + 17, UiTheme.accent(), shadow);
        String fileName = video.getFileName().toString();
        graphics.text(font, fileName, px + 18, py + 34, UiTheme.muted(), shadow);
        graphics.fill(videoX, videoY, videoX + videoW, videoY + videoH, 0xFF05070A);
        if (textureId != null && textureWidth > 0 && textureHeight > 0) {
            double scale = Math.min((double) videoW / textureWidth, (double) videoH / textureHeight);
            int drawW = Math.max(1, (int) Math.round(textureWidth * scale));
            int drawH = Math.max(1, (int) Math.round(textureHeight * scale));
            drawTexture(graphics, videoX + (videoW - drawW) / 2, videoY + (videoH - drawH) / 2, drawW, drawH);
        } else {
            String waiting = error.isEmpty() ? "Загружаю видео…" : error;
            graphics.text(font, waiting, videoX + (videoW - font.width(waiting)) / 2,
                    videoY + videoH / 2, 0xFFFFFFFF, true);
        }
        long duration = RecorderService.durationMillis(video);
        String time = RecorderService.formatDuration(currentPositionMillis()) + " / "
                + (duration > 0L ? RecorderService.formatDuration(duration) : "--:--:--");
        graphics.text(font, time + " · без звука", px + 18, py + ph - 53, UiTheme.muted(), shadow);
        if (finished && !error.isEmpty()) graphics.text(font, error, px + 18, py + ph - 53, 0xFFFF7777, shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawTexture(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        try {
            if (blit12 == null) {
                for (Method method : graphics.getClass().getMethods()) {
                    if (method.getName().equals("blit") && method.getParameterCount() == 12) {
                        blit12 = method;
                        break;
                    }
                }
            }
            if (blit12 == null) return;
            Class<?>[] parameters = blit12.getParameterTypes();
            int[] values = {x, y, 0, 0, w, h, textureWidth, textureHeight, textureWidth, textureHeight};
            Object[] args = new Object[12];
            args[0] = RenderPipelines.GUI_TEXTURED;
            args[1] = textureId;
            for (int i = 0; i < values.length; i++) {
                args[i + 2] = parameters[i + 2] == float.class ? (Object) Float.valueOf(values[i]) : Integer.valueOf(values[i]);
            }
            blit12.invoke(graphics, args);
        } catch (Throwable ignored) {}
    }

    private void closeViewer() {
        disposeViewer();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private void disposeViewer() {
        if (disposed) return;
        disposed = true;
        stopDecoder();
        decoder.shutdownNow();
        closeQuietly(decodedFrame.getAndSet(null));
        releaseTexture();
    }

    @Override
    public void onClose() {
        closeViewer();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
