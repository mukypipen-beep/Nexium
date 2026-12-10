package com.example.nicktab;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** In-mod, real-time video playback backed by FFmpeg's raw frame decoder. */
public final class RecorderPlayerScreen extends Screen {
    private static final Pattern VIDEO_SIZE = Pattern.compile("Video:.*?(\\d{2,5})x(\\d{2,5})");
    private static final Pattern VIDEO_FPS = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s+fps\\b");
    private static final Pattern DURATION = Pattern.compile("Duration:\\s*(\\d{2}):(\\d{2}):(\\d{2}(?:\\.\\d+)?)");
    private static Method blit12;
    private static final AtomicBoolean decoderWarmupStarted = new AtomicBoolean();

    private final Screen parent;
    private final Path video;
    private final VideoPlayback playback;
    private int px, py, pw, ph, videoX, videoY, videoW, videoH, seekX, seekY, seekW;
    private static final int PLAYBACK_TEXTURE_COUNT = 3;
    // Use the source frame rate without an artificial playback-speed multiplier.
    private static final double PLAYBACK_SPEED = 1.00;
    private final DynamicTexture[] textures = new DynamicTexture[PLAYBACK_TEXTURE_COUNT];
    private final Identifier[] textureIds = new Identifier[PLAYBACK_TEXTURE_COUNT];
    private int activeTextureIndex = -1;
    private boolean textureReady;
    private String textureError = "";
    private String clipboardMessage = "";

    /**
     * Decode a few frames from the latest completed recording in the background.
     * This primes FFmpeg's H.264 decoder and filesystem cache before the player is opened.
     */
    public static void warmupDecoder() {
        if (!decoderWarmupStarted.compareAndSet(false, true)) return;
        Path latest = RecorderService.recordings().stream().findFirst().orElse(null);
        if (latest == null) {
            decoderWarmupStarted.set(false);
            return;
        }
        Thread worker = new Thread(() -> {
            Process process = null;
            try {
                process = new ProcessBuilder(RecorderService.ffmpegExecutable().toString(),
                        "-hide_banner", "-loglevel", "error", "-nostdin", "-threads", "1",
                        "-i", latest.toAbsolutePath().toString(), "-map", "0:v:0",
                        "-frames:v", "4", "-an", "-f", "null", "-")
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (!process.waitFor(4L, TimeUnit.SECONDS)) process.destroyForcibly();
            } catch (Throwable ignored) {
                if (process != null) process.destroyForcibly();
                decoderWarmupStarted.set(false);
            }
        }, "nexium-player-decoder-warmup");
        worker.setDaemon(true);
        worker.start();
    }

    public RecorderPlayerScreen(Screen parent, Path video) {
        super(Component.literal("Nexium — Видеозапись"));
        this.parent = parent;
        this.video = video;
        // Keep the GUI decode/upload workload bounded; the source recording remains untouched.
        int maxWidth = 1280;
        int maxHeight = 720;
        this.playback = new VideoPlayback(video, maxWidth, maxHeight);
        this.playback.start();
    }

    @Override
    protected void init() {
        pw = Math.max(320, width - 24);
        ph = Math.max(240, height - 20);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        videoX = px + 16;
        videoY = py + 42;
        videoW = pw - 32;
        videoH = ph - 112;
        seekX = px + 16;
        seekY = py + ph - 54;
        seekW = pw - 32;
        int buttonsY = py + ph - 34;
        int buttonWidth = Math.max(88, (pw - 48) / 3);
        addRenderableWidget(Button.builder(Component.literal("Пауза"), b -> playback.togglePaused())
                .bounds(px + 16, buttonsY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Копировать видео"), b -> copyVideoToClipboard())
                .bounds(px + (pw - buttonWidth) / 2, buttonsY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(px + pw - 16 - buttonWidth, buttonsY, buttonWidth, 20).build());
    }

    private void copyVideoToClipboard() {
        if (!java.nio.file.Files.isRegularFile(video)) {
            clipboardMessage = "Файл видео не найден";
            return;
        }
        try {
            File file = video.toAbsolutePath().normalize().toFile();
            Transferable files = new Transferable() {
                private final DataFlavor[] flavors = { DataFlavor.javaFileListFlavor };
                @Override public DataFlavor[] getTransferDataFlavors() { return flavors.clone(); }
                @Override public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.javaFileListFlavor.equals(flavor);
                }
                @Override public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                    if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
                    return java.util.List.of(file);
                }
            };
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(files, null);
            clipboardMessage = "Видео скопировано — можно вставить через Ctrl + V";
        } catch (Exception error) {
            clipboardMessage = "Не удалось скопировать видео: " + shortError(error);
        }
    }

    @Override
    public boolean isPauseScreen() { return true; }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xD9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        uploadNewestFrame();
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM / ВИДЕО", px + 18, py + 17, UiTheme.accent(), shadow);
        String name = video.getFileName().toString();
        graphics.text(font, name, px + pw - font.width(name) - 18, py + 17, UiTheme.muted(), shadow);
        graphics.fill(videoX, videoY, videoX + videoW, videoY + videoH, 0xFF05070B);

        if (textureReady && activeTextureIndex >= 0 && textureIds[activeTextureIndex] != null && textureError.isBlank()
                && playback.width() > 0 && playback.height() > 0) {
            drawVideo(graphics);
        } else {
            String status = !textureError.isBlank() ? textureError
                    : !playback.error().isBlank() ? playback.error()
                    : playback.loading() ? "Подготовка видео…" : "Декодирование кадров…";
            graphics.text(font, status,
                    videoX + (videoW - font.width(status)) / 2,
                    videoY + (videoH - font.lineHeight) / 2, 0xFFE6EAF2, shadow);
        }

        graphics.text(font, clipboardMessage.isBlank() ? playback.status() : clipboardMessage,
                px + 18, py + ph - 76, clipboardMessage.isBlank() ? UiTheme.muted() : UiTheme.accent(), shadow);
        graphics.fill(seekX, seekY, seekX + seekW, seekY + 5, 0xFF414A5A);
        long duration = playback.durationMillis();
        if (duration > 0L) {
            double progress = Math.max(0.0, Math.min(1.0, (double) playback.positionMillis() / duration));
            graphics.fill(seekX, seekY, seekX + (int) Math.round(seekW * progress), seekY + 5, UiTheme.accent());
            graphics.fill(seekX + (int) Math.round(seekW * progress) - 3, seekY - 3,
                    seekX + (int) Math.round(seekW * progress) + 3, seekY + 8, UiTheme.accent());
        }
        String time = RecorderService.formatDuration(playback.positionMillis()) + " / "
                + RecorderService.formatDuration(duration);
        graphics.text(font, time, px + pw - font.width(time) - 18, py + ph - 76, UiTheme.muted(), shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void uploadNewestFrame() {
        VideoPlayback.Frame frame = playback.takeNewestFrame();
        if (frame == null) return;
        try {
            int nextIndex = (activeTextureIndex + 1) % PLAYBACK_TEXTURE_COUNT;
            DynamicTexture nextTexture = textures[nextIndex];
            if (nextTexture == null) {
                NativeImage image = new NativeImage(NativeImage.Format.RGBA, playback.width(), playback.height(), false);
                nextTexture = new DynamicTexture((Supplier<String>) () -> "nexium-video-player-" + nextIndex, image);
                makeSmooth(nextTexture);
                Identifier nextId = Identifier.fromNamespaceAndPath("nicktab", "video/player_" + System.identityHashCode(this) + "_" + nextIndex);
                Minecraft.getInstance().getTextureManager().register(nextId, nextTexture);
                textures[nextIndex] = nextTexture;
                textureIds[nextIndex] = nextId;
            }
            ByteBuffer pixels = nextTexture.getPixels().getPixelBytes();
            pixels.clear();
            pixels.put(frame.pixels);
            pixels.clear();
            nextTexture.upload();
            activeTextureIndex = nextIndex;
            textureReady = true;
        } catch (Throwable error) {
            textureError = "Ошибка текстуры: " + shortError(error);
        } finally {
            playback.recycle(frame);
        }
    }

    /** Enable linear filtering so the video scales smoothly in the GUI. */
    private static void makeSmooth(DynamicTexture texture) {
        for (Method method : texture.getClass().getMethods()) {
            if (!method.getName().equals("setFilter")) continue;
            Class<?>[] types = method.getParameterTypes();
            Object[] args = new Object[types.length];
            boolean usable = true;
            for (int i = 0; i < types.length; i++) {
                if (types[i] == boolean.class) args[i] = i == 0;
                else if (types[i].isEnum()) {
                    for (Object value : types[i].getEnumConstants()) {
                        if (((Enum<?>) value).name().equals("LINEAR")) { args[i] = value; break; }
                    }
                    usable &= args[i] != null;
                } else usable = false;
            }
            if (!usable) continue;
            try { method.invoke(texture, args); return; }
            catch (Throwable ignored) { /* try another compatible overload */ }
        }
    }

    private void drawVideo(GuiGraphicsExtractor graphics) {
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
            double scale = Math.min((double) videoW / playback.width(), (double) videoH / playback.height());
            int drawW = Math.max(1, (int) Math.round(playback.width() * scale));
            int drawH = Math.max(1, (int) Math.round(playback.height() * scale));
            int drawX = videoX + (videoW - drawW) / 2;
            int drawY = videoY + (videoH - drawH) / 2;
            Class<?>[] parameterTypes = blit12.getParameterTypes();
            int[] values = {drawX, drawY, 0, 0, drawW, drawH, playback.width(), playback.height(), playback.width(), playback.height()};
            Object[] args = new Object[12];
            args[0] = RenderPipelines.GUI_TEXTURED;
            args[1] = textureIds[activeTextureIndex];
            for (int i = 0; i < values.length; i++) {
                if (parameterTypes[i + 2] == float.class) {
                    args[i + 2] = Float.valueOf(values[i]);
                } else {
                    args[i + 2] = Integer.valueOf(values[i]);
                }
            }
            blit12.invoke(graphics, args);
        } catch (Throwable error) {
            textureError = "Ошибка отображения: " + shortError(error);
        }
    }

    private static String shortError(Throwable error) {
        String text = error.getMessage();
        if (text == null || text.isBlank()) text = error.getClass().getSimpleName();
        return text.length() > 90 ? text.substring(0, 87) + "..." : text;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && event.y() >= seekY - 5 && event.y() <= seekY + 10
                && event.x() >= seekX && event.x() <= seekX + seekW && playback.durationMillis() > 0L) {
            double fraction = Math.max(0.0, Math.min(1.0, (event.x() - seekX) / (double) seekW));
            playback.seekTo((long) (playback.durationMillis() * fraction));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 32) {
            playback.togglePaused();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        playback.close();
        for (int i = 0; i < PLAYBACK_TEXTURE_COUNT; i++) {
            Identifier id = textureIds[i];
            if (id != null) {
                try { Minecraft.getInstance().getTextureManager().release(id); } catch (Throwable ignored) {}
                textureIds[i] = null;
                textures[i] = null;
            } else if (textures[i] != null) {
                try { textures[i].close(); } catch (Throwable ignored) {}
                textures[i] = null;
            }
        }
        activeTextureIndex = -1;
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private static final class VideoPlayback {
        private static final Pattern SIZE_ONLY = Pattern.compile("\\b(\\d{2,5})x(\\d{2,5})\\b");
        private final Path video;
        private final int maxWidth, maxHeight;
        private final Object control = new Object();
        private static final int FRAME_BUFFER_COUNT = 12;
        private static final int STARTUP_PREFILL_FRAMES = 6;
        private final ArrayBlockingQueue<Frame> availableFrames = new ArrayBlockingQueue<>(FRAME_BUFFER_COUNT);
        private final ArrayBlockingQueue<Frame> decodedFramesQueue = new ArrayBlockingQueue<>(FRAME_BUFFER_COUNT);
        private volatile Process process;
        private volatile Thread worker;
        private volatile boolean stopped;
        private volatile boolean paused;
        private volatile boolean loading = true;
        private volatile boolean finished;
        private volatile String error = "";
        private volatile int width, height;
        private volatile double fps = 30.0;
        private volatile long durationMillis;
        private volatile long positionMillis;
        private volatile long decodedFrames;
        private final long startedAt = System.currentTimeMillis();
        private long requestedSeekMillis = 0L;
        private long playbackStartNanos;
        private long playbackStartFrame;
        private long pausedAtNanos;
        private long accumulatedPauseNanos;

        private static final class Frame {
            private final byte[] pixels;
            private long number;
            private Frame(int size) { pixels = new byte[size]; }
        }

        private VideoPlayback(Path video, int maxWidth, int maxHeight) {
            this.video = video;
            this.maxWidth = Math.min(4096, maxWidth);
            this.maxHeight = Math.min(4096, maxHeight);
        }

        private void start() {
            worker = new Thread(this::decode, "nexium-video-playback");
            worker.setDaemon(true);
            worker.start();
        }

        private int width() { return width; }
        private int height() { return height; }
        private boolean loading() { return loading; }
        private String error() { return error; }
        private long durationMillis() { return durationMillis; }
        private long positionMillis() { return positionMillis; }
        private boolean finished() { return finished; }
        private String status() {
            if (!error.isBlank()) return error;
            if (finished) return "Воспроизведение завершено";
            if (paused) return "Пауза";
            if (!loading && decodedFrames == 0L && System.currentTimeMillis() - startedAt > 5000L) {
                return "FFmpeg запущен, но кадры ещё не поступили";
            }
            return "Воспроизведение · " + width + "×" + height + " · " + Math.round(fps)
                    + " FPS";
        }

        private void togglePaused() {
            synchronized (control) {
                if (finished) {
                    requestedSeekMillis = 0L;
                    finished = false;
                    positionMillis = 0L;
                    resetClockAndFrames();
                    Process current = process;
                    if (current != null) current.destroyForcibly();
                } else {
                    paused = !paused;
                    if (paused) {
                        pausedAtNanos = System.nanoTime();
                    } else if (playbackStartNanos != 0L) {
                        accumulatedPauseNanos += System.nanoTime() - pausedAtNanos;
                    }
                }
                control.notifyAll();
            }
        }

        private void seekTo(long millis) {
            synchronized (control) {
                requestedSeekMillis = Math.max(0L, Math.min(durationMillis, millis));
                positionMillis = requestedSeekMillis;
                finished = false;
                resetClockAndFrames();
                Process current = process;
                if (current != null) current.destroyForcibly();
                control.notifyAll();
            }
        }

        private Frame takeNewestFrame() {
            synchronized (control) {
                Frame first = decodedFramesQueue.peek();
                if (first == null) return null;
                if (playbackStartNanos == 0L
                        && decodedFramesQueue.size() < STARTUP_PREFILL_FRAMES && !finished) return null;
                long now = paused ? pausedAtNanos : System.nanoTime();
                if (playbackStartNanos == 0L) {
                    playbackStartNanos = now;
                    playbackStartFrame = first.number;
                    accumulatedPauseNanos = 0L;
                }
                long targetFrame = targetFrameLocked(now);
                Frame selected = null;
                Frame candidate;
                while ((candidate = decodedFramesQueue.peek()) != null && candidate.number <= targetFrame) {
                    decodedFramesQueue.poll();
                    if (selected != null) availableFrames.offer(selected);
                    selected = candidate;
                }
                if (selected != null) positionMillis = (long) (selected.number * 1000.0 / fps);
                return selected;
            }
        }

        /** Must be called while holding control. */
        private long targetFrameLocked(long now) {
            if (playbackStartNanos == 0L) return Long.MIN_VALUE;
            long elapsed = Math.max(0L, now - playbackStartNanos - accumulatedPauseNanos);
            return playbackStartFrame + (long) Math.floor(elapsed * fps * PLAYBACK_SPEED / 1_000_000_000.0);
        }

        private void resetClockAndFrames() {
            playbackStartNanos = 0L;
            playbackStartFrame = 0L;
            pausedAtNanos = paused ? System.nanoTime() : 0L;
            accumulatedPauseNanos = 0L;
            Frame frame;
            while ((frame = decodedFramesQueue.poll()) != null) availableFrames.offer(frame);
        }

        private void recycle(Frame frame) { if (frame != null) availableFrames.offer(frame); }

        private void decode() {
            try {
                MediaInfo info = probe(video);
                if (info.width <= 0 || info.height <= 0) throw new IOException("FFmpeg не нашёл видеопоток");
                double fit = Math.min(1.0, Math.min((double) maxWidth / info.width, (double) maxHeight / info.height));
                width = Math.max(2, ((int) Math.floor(info.width * fit)) & ~1);
                height = Math.max(2, ((int) Math.floor(info.height * fit)) & ~1);
                int recordedFps = RecorderService.recordingFps(video);
                fps = recordedFps > 0 ? recordedFps
                        : (info.fps > 0.0 && Double.isFinite(info.fps) ? Math.min(60.0, info.fps) : 30.0);
                durationMillis = RecorderService.durationMillis(video) > 0L
                        ? RecorderService.durationMillis(video) : info.durationMillis;
                int frameBytes = Math.multiplyExact(Math.multiplyExact(width, height), 4);
                for (int i = 0; i < FRAME_BUFFER_COUNT; i++) availableFrames.add(new Frame(frameBytes));
                loading = false;
                playbackLoop();
            } catch (Throwable failure) {
                if (!stopped) error = "Ошибка воспроизведения: " + shortMessage(failure);
                loading = false;
            } finally {
                loading = false;
                stopped = true;
                Process current = process;
                if (current != null) current.destroyForcibly();
            }
        }

        private void playbackLoop() throws Exception {
            while (!stopped) {
                long seek;
                synchronized (control) {
                    while (!stopped && requestedSeekMillis < 0L) control.wait(250L);
                    if (stopped) return;
                    seek = requestedSeekMillis;
                    requestedSeekMillis = -1L;
                }
                ListBuilder args = new ListBuilder(RecorderService.ffmpegExecutable().toString())
                        .add("-hide_banner", "-loglevel", "error", "-nostdin");
                if (seek > 0L) args.add("-ss", String.format(java.util.Locale.ROOT, "%.3f", seek / 1000.0));
                String outputRate = String.format(java.util.Locale.ROOT, "%.3f", fps);
                args.add("-i", video.toAbsolutePath().toString(), "-map", "0:v:0", "-an", "-sn", "-dn",
                        "-vf", "fps=fps=" + outputRate + ":round=near,scale=" + width + ":" + height + ":flags=bilinear",
                        "-fps_mode", "passthrough", "-c:v", "rawvideo", "-pix_fmt", "rgba", "-f", "rawvideo", "pipe:1");
                Process active = new ProcessBuilder(args.values()).start();
                process = active;
                ByteArrayOutputStream diagnostics = new ByteArrayOutputStream();
                Thread errorReader = drainErrors(active, diagnostics);
                long frameNumber = Math.round(seek * fps / 1000.0);
                boolean ended = false;
                int exitCode = -1;
                try (DataInputStream input = new DataInputStream(active.getInputStream())) {
                    while (!stopped && process == active) {
                        Frame frame = availableFrames.poll(250L, TimeUnit.MILLISECONDS);
                        if (frame == null) continue;
                        try {
                            input.readFully(frame.pixels);
                        } catch (EOFException end) {
                            availableFrames.offer(frame);
                            ended = true;
                            break;
                        }
                        frame.number = frameNumber++;
                        boolean queued = false;
                        while (!stopped && process == active && !queued) {
                            synchronized (control) {
                                long now = paused ? pausedAtNanos : System.nanoTime();
                                long targetFrame = targetFrameLocked(now);
                                Frame stale;
                                while ((stale = decodedFramesQueue.peek()) != null
                                        && stale.number <= targetFrame) {
                                    decodedFramesQueue.poll();
                                    availableFrames.offer(stale);
                                }
                                queued = decodedFramesQueue.offer(frame);
                                if (!queued && !stopped && process == active) control.wait(10L);
                            }
                        }
                        if (!queued) {
                            availableFrames.offer(frame);
                            break;
                        }
                        decodedFrames++;
                    }
                } finally {
                    if (process == active) process = null;
                    if (active.isAlive() && !ended) active.destroyForcibly();
                    if (active.isAlive()) active.waitFor(1L, TimeUnit.SECONDS);
                    if (active.isAlive()) active.destroyForcibly();
                    if (!active.isAlive()) exitCode = active.exitValue();
                    errorReader.join(250L);
                }
                synchronized (control) {
                    if (stopped) return;
                    if (requestedSeekMillis >= 0L) continue;
                    if (ended && exitCode != 0) {
                        String detail = diagnostics.toString(StandardCharsets.UTF_8).trim();
                        error = "Декодер завершился с ошибкой" + (detail.isBlank() ? "" : ": " + detail);
                    }
                    if (ended) {
                        finished = true;
                        positionMillis = durationMillis;
                    }
                }
            }
        }

        private Thread drainErrors(Process active, ByteArrayOutputStream diagnostics) {
            Thread reader = new Thread(() -> {
                try (InputStream stream = active.getErrorStream()) { stream.transferTo(diagnostics); }
                catch (IOException ignored) {}
            }, "nexium-video-playback-errors");
            reader.setDaemon(true);
            reader.start();
            return reader;
        }

        private MediaInfo probe(Path video) throws Exception {
            Process probe = new ProcessBuilder(RecorderService.ffmpegExecutable().toString(), "-hide_banner", "-i",
                    video.toAbsolutePath().toString()).redirectErrorStream(true).start();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                try (InputStream stream = probe.getInputStream()) { stream.transferTo(output); }
                catch (IOException ignored) {}
            }, "nexium-video-probe");
            reader.setDaemon(true);
            reader.start();
            if (!probe.waitFor(5L, TimeUnit.SECONDS)) probe.destroyForcibly();
            reader.join(500L);
            String log = output.toString(StandardCharsets.UTF_8);
            Matcher sizeMatcher = VIDEO_SIZE.matcher(log);
            if (!sizeMatcher.find()) sizeMatcher = SIZE_ONLY.matcher(log);
            if (!sizeMatcher.find(0)) throw new IOException("не удалось определить размер видео");
            int sourceWidth = Integer.parseInt(sizeMatcher.group(1));
            int sourceHeight = Integer.parseInt(sizeMatcher.group(2));
            Matcher fpsMatcher = VIDEO_FPS.matcher(log);
            double sourceFps = fpsMatcher.find() ? Double.parseDouble(fpsMatcher.group(1)) : 30.0;
            long duration = RecorderService.durationMillis(video);
            if (duration <= 0L) {
                Matcher durationMatcher = DURATION.matcher(log);
                if (durationMatcher.find()) {
                    double seconds = Integer.parseInt(durationMatcher.group(1)) * 3600.0
                            + Integer.parseInt(durationMatcher.group(2)) * 60.0
                            + Double.parseDouble(durationMatcher.group(3));
                    duration = (long) (seconds * 1000.0);
                }
            }
            return new MediaInfo(sourceWidth, sourceHeight, sourceFps, duration);
        }

        private void close() {
            synchronized (control) {
                stopped = true;
                resetClockAndFrames();
                control.notifyAll();
            }
            Process current = process;
            if (current != null) current.destroyForcibly();
            Thread thread = worker;
            if (thread != null) thread.interrupt();
        }

        private static String shortMessage(Throwable error) {
            String message = error.getMessage();
            if (message == null || message.isBlank()) message = error.getClass().getSimpleName();
            return message.length() > 100 ? message.substring(0, 97) + "..." : message;
        }

        private record MediaInfo(int width, int height, double fps, long durationMillis) {}
    }

    private static final class ListBuilder {
        private final java.util.ArrayList<String> args = new java.util.ArrayList<>();
        private ListBuilder(String executable) { args.add(executable); }
        private ListBuilder add(String... values) { java.util.Collections.addAll(args, values); return this; }
        private java.util.List<String> values() { return args; }
    }
}
