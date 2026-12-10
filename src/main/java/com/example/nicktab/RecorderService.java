package com.example.nicktab;

import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Local Windows screen recorder backed by a privately installed FFmpeg build. */
public final class RecorderService {
    public enum State { IDLE, INSTALLING, ARMING, RECORDING, PAUSED, STOPPING, ERROR }
    private enum CaptureMode { DESKTOP_DUPLICATION, GDI }
    private record VideoEncoder(String name, List<String> options, boolean hardware, boolean directFrames) {}
    public record CaptureDisplay(String name, int x, int y, int width, int height, int outputIndex) {
        public String label(int index, int total) {
            return "Экран " + (index + 1) + "/" + total + " · " + width + "×" + height;
        }
    }

    private static final long LIMIT_BYTES = 10L * 1024L * 1024L * 1024L;
    private static final long WARNING_BYTES = 512L * 1024L * 1024L;
    private static final String FFMPEG_URL = "https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip";
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static volatile State state = State.IDLE;
    private static volatile String message = "";
    private static volatile Process process;
    private static volatile Path currentVideo;
    private static volatile long recordingStarted;
    private static volatile long pausedAt;
    private static volatile long pausedTotal;
    private static volatile boolean startAfterInstall;
    private static final AtomicBoolean installing = new AtomicBoolean();
    private static final AtomicBoolean encoderPreparing = new AtomicBoolean();
    private static final AtomicBoolean worldWarmupStarted = new AtomicBoolean();
    private static volatile boolean warmupInProgress;
    private static volatile boolean startRequestedDuringWarmup;
    private static volatile VideoEncoder selectedEncoder;
    private static volatile CaptureMode selectedCaptureMode;
    private static volatile CaptureDisplay pendingDisplay;
    private static volatile VideoEncoder pendingEncoder;
    private static volatile CaptureMode pendingCaptureMode;
    private static volatile int armingTicks;
    private static final Set<Path> thumbnailsInProgress = ConcurrentHashMap.newKeySet();
    private static final Set<Path> thumbnailsFailed = ConcurrentHashMap.newKeySet();
    private static volatile int selectedDisplayIndex;
    private static volatile int captureFps = loadCaptureFps();
    private static volatile int currentRecordingFps = 30;

    private RecorderService() {}

    public static State state() { return state; }
    public static String message() { return message; }
    public static boolean recording() { return state == State.RECORDING || state == State.PAUSED || state == State.STOPPING; }
    public static boolean paused() { return state == State.PAUSED; }
    public static int captureFps() { return captureFps; }

    public static void toggleCaptureFps() {
        captureFps = captureFps == 60 ? 30 : 60;
        Path config = FabricLoader.getInstance().getConfigDir().resolve("nexium").resolve("recorder.properties");
        try {
            Files.createDirectories(config.getParent());
            java.util.Properties properties = new java.util.Properties();
            properties.setProperty("capture_fps", Integer.toString(captureFps));
            try (var output = Files.newOutputStream(config)) {
                properties.store(output, "Nexium recorder settings");
            }
        } catch (IOException ignored) {}
    }

    private static int loadCaptureFps() {
        Path config = FabricLoader.getInstance().getConfigDir().resolve("nexium").resolve("recorder.properties");
        try (InputStream input = Files.newInputStream(config)) {
            java.util.Properties properties = new java.util.Properties();
            properties.load(input);
            return "30".equals(properties.getProperty("capture_fps")) ? 30 : 60;
        } catch (IOException ignored) {
            return 60;
        }
    }
    /** Begin expensive capture/encoder checks away from the render thread after joining a world. */
    public static void warmupOnWorldJoin() {
        if (!isWindows() || !worldWarmupStarted.compareAndSet(false, true)) return;
        final List<CaptureDisplay> displays = captureDisplays();
        if (displays.isEmpty()) { worldWarmupStarted.set(false); return; }
        final CaptureDisplay display = displays.get(Math.min(selectedDisplayIndex(), displays.size() - 1));
        warmupInProgress = true;
        message = "Подготавливаю запись в фоне...";
        Thread worker = new Thread(() -> {
            try {
                if (!Files.isRegularFile(ffmpegExe())) installFfmpeg();
                CaptureMode mode = testDesktopDuplication(display)
                        ? CaptureMode.DESKTOP_DUPLICATION : CaptureMode.GDI;
                VideoEncoder encoder = chooseEncoder(display, mode);
                MinecraftExecutor.execute(() -> {
                    selectedEncoder = encoder;
                    selectedCaptureMode = mode;
                    warmupInProgress = false;
                    message = "Запись подготовлена";
                    RecorderPlayerScreen.warmupDecoder();
                    if (startRequestedDuringWarmup) {
                        startRequestedDuringWarmup = false;
                        startProcess(display, encoder, mode);
                    }
                });
            } catch (Throwable error) {
                MinecraftExecutor.execute(() -> {
                    warmupInProgress = false;
                    worldWarmupStarted.set(false);
                    message = "Фоновая подготовка не удалась; подготовлю при записи";
                    if (startRequestedDuringWarmup) {
                        startRequestedDuringWarmup = false;
                        start();
                    }
                });
            }
        }, "nexium-world-recorder-warmup");
        worker.setDaemon(true);
        worker.start();
    }

    /** Cancel a queued start if the player leaves the world before warmup completes. */
    public static void cancelQueuedStart() {
        startRequestedDuringWarmup = false;
    }

    public static void clientTick() {
        if (state != State.ARMING || --armingTicks > 0) return;
        CaptureDisplay display = pendingDisplay;
        VideoEncoder encoder = pendingEncoder;
        CaptureMode captureMode = pendingCaptureMode;
        pendingDisplay = null;
        pendingEncoder = null;
        pendingCaptureMode = null;
        if (display != null && encoder != null && captureMode != null) {
            startProcess(display, encoder, captureMode);
        }
    }
    public static long elapsedMillis() {
        if (!recording()) return 0L;
        long now = state == State.PAUSED ? pausedAt : System.currentTimeMillis();
        return Math.max(0L, now - recordingStarted - pausedTotal);
    }
    public static Path recordingsDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("nexium").resolve("recordings");
    }
    private static Path ffmpegDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("nexium").resolve("ffmpeg").resolve("bin");
    }
    private static Path ffmpegExe() { return ffmpegDir().resolve("ffmpeg.exe"); }
    public static Path ffmpegExecutable() { return ffmpegExe(); }

    public static List<CaptureDisplay> captureDisplays() {
        try {
            PointerBuffer monitors = GLFW.glfwGetMonitors();
            if (monitors == null || monitors.limit() == 0) return fallbackDisplay();
            List<CaptureDisplay> result = new ArrayList<>();
            long primary = GLFW.glfwGetPrimaryMonitor();
            if (primary != 0L) addDisplay(result, primary, monitorIndex(monitors, primary));
            for (int i = 0; i < monitors.limit(); i++) {
                long monitor = monitors.get(i);
                if (monitor != primary) addDisplay(result, monitor, i);
            }
            return result.isEmpty() ? fallbackDisplay() : result;
        } catch (Throwable ignored) {
            return fallbackDisplay();
        }
    }

    private static int monitorIndex(PointerBuffer monitors, long monitor) {
        for (int i = 0; i < monitors.limit(); i++) if (monitors.get(i) == monitor) return i;
        return 0;
    }

    private static void addDisplay(List<CaptureDisplay> result, long monitor, int outputIndex) {
        GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
        if (mode == null) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer x = stack.mallocInt(1);
            IntBuffer y = stack.mallocInt(1);
            GLFW.glfwGetMonitorPos(monitor, x, y);
            String name = GLFW.glfwGetMonitorName(monitor);
            result.add(new CaptureDisplay(name == null ? "Экран" : name,
                    x.get(0), y.get(0), Math.max(1, mode.width()), Math.max(1, mode.height()), outputIndex));
        }
    }

    private static List<CaptureDisplay> fallbackDisplay() {
        try {
            var window = Minecraft.getInstance().getWindow();
            return List.of(new CaptureDisplay("Окно игры", 0, 0,
                    Math.max(1, window.getWidth()), Math.max(1, window.getHeight()), 0));
        } catch (Throwable ignored) {
            return List.of(new CaptureDisplay("Основной экран", 0, 0, 1280, 720, 0));
        }
    }

    public static int selectedDisplayIndex() {
        int count = captureDisplays().size();
        if (count == 0) return 0;
        selectedDisplayIndex = Math.floorMod(selectedDisplayIndex, count);
        return selectedDisplayIndex;
    }

    public static void nextCaptureDisplay() {
        int count = captureDisplays().size();
        if (count > 1) selectedDisplayIndex = (selectedDisplayIndex() + 1) % count;
    }

    public static synchronized void start() {
        if (recording()) { message = "Запись уже активна"; return; }
        if (warmupInProgress) {
            startRequestedDuringWarmup = true;
            message = "Запрос записи сохранён — запуск после подготовки";
            return;
        }
        if (state == State.INSTALLING || state == State.ARMING) {
            startRequestedDuringWarmup = true;
            message = "Запрос записи сохранён — запуск после подготовки";
            return;
        }
        if (encoderPreparing.get()) { message = "Подбираю режим записи..."; return; }
        if (!isWindows()) { state = State.ERROR; message = "Запись доступна только в Windows"; return; }
        try {
            Files.createDirectories(recordingsDir());
            long used = usedBytes();
            if (used >= LIMIT_BYTES) {
                state = State.ERROR;
                message = "Хранилище заполнено: удали старые записи";
                return;
            }
        } catch (IOException error) {
            state = State.ERROR; message = "Не удалось открыть папку записей"; return;
        }
        if (Files.isRegularFile(ffmpegExe())) {
            prepareAndStart();
            return;
        }
        if (!installing.compareAndSet(false, true)) {
            startAfterInstall = true;
            message = "Подготавливаю FFmpeg...";
            return;
        }
        startAfterInstall = true;
        state = State.INSTALLING;
        message = "Первый запуск: загружаю FFmpeg...";
        Thread worker = new Thread(() -> {
            try {
                installFfmpeg();
                MinecraftExecutor.execute(() -> {
                    installing.set(false);
                    if (startAfterInstall) prepareAndStart();
                    else { state = State.IDLE; message = "FFmpeg готов"; }
                });
            } catch (Exception error) {
                installing.set(false);
                state = State.ERROR;
                String detail = error.getMessage();
                if (detail == null || detail.isBlank()) detail = error.getClass().getSimpleName();
                if (detail.length() > 150) detail = detail.substring(0, 147) + "...";
                reportError("Ошибка FFmpeg: " + detail,
                        "Nexium FFmpeg installation failed\n" + exceptionDetails(error));
            }
        }, "nexium-ffmpeg-installer");
        worker.setDaemon(true);
        worker.start();
    }

    private static void installFfmpeg() throws Exception {
        String stage = "подготовка папки";
        Path root = ffmpegDir().getParent();
        Path archive = root.resolve("ffmpeg-download.zip");
        try {
            Files.createDirectories(ffmpegDir());
            Files.deleteIfExists(archive);

            stage = "загрузка архива";
            var client = java.net.http.HttpClient.newBuilder()
                    .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(25)).build();
            var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(FFMPEG_URL))
                    .timeout(Duration.ofMinutes(5)).header("User-Agent", "Nexium-Recorder").GET().build();
            var response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofFile(
                    archive, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("HTTP " + response.statusCode());
            }

            stage = "получение SHA-256";
            var checksumRequest = java.net.http.HttpRequest.newBuilder(java.net.URI.create(FFMPEG_URL + ".sha256"))
                    .timeout(Duration.ofSeconds(30)).header("User-Agent", "Nexium-Recorder").GET().build();
            var checksumResponse = client.send(checksumRequest,
                    java.net.http.HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (checksumResponse.statusCode() < 200 || checksumResponse.statusCode() >= 300) {
                throw new IOException("SHA-256 HTTP " + checksumResponse.statusCode());
            }
            String checksumText = checksumResponse.body().trim();
            String expectedHash = checksumText.isEmpty() ? "" : checksumText.split("\\s+")[0].toLowerCase(Locale.ROOT);
            if (!expectedHash.matches("[0-9a-f]{64}")) {
                throw new IOException("сервер вернул некорректную контрольную сумму");
            }

            stage = "проверка архива";
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            try (InputStream check = Files.newInputStream(archive)) {
                byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = check.read(buffer)) >= 0) {
                    if (count > 0) digest.update(buffer, 0, count);
                }
            }
            String actualHash = java.util.HexFormat.of().formatHex(digest.digest());
            if (!actualHash.equals(expectedHash)) {
                throw new IOException("контрольная сумма архива не совпала");
            }

            stage = "распаковка архива";
            boolean found = false;
            try (InputStream in = Files.newInputStream(archive); ZipInputStream zip = new ZipInputStream(in)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName().replace('\\', '/');
                    int bin = name.indexOf("/bin/");
                    if (bin >= 0 && !entry.isDirectory()) {
                        String relative = name.substring(bin + 5);
                        if (!relative.isBlank() && !relative.contains("..") && !relative.contains("/")) {
                            Path out = ffmpegDir().resolve(relative);
                            Files.copy(zip, out, StandardCopyOption.REPLACE_EXISTING);
                            if (relative.equalsIgnoreCase("ffmpeg.exe")) found = true;
                        }
                    } else if (!entry.isDirectory() && name.toLowerCase(Locale.ROOT).endsWith("license.txt")) {
                        Path license = root.resolve("FFmpeg-LICENSE.txt");
                        Files.copy(zip, license, StandardCopyOption.REPLACE_EXISTING);
                    }
                    zip.closeEntry();
                }
            }
            if (!found || !Files.isRegularFile(ffmpegExe())) {
                throw new IOException("в архиве не найден ffmpeg.exe");
            }
        } catch (Exception error) {
            String detail = error.getMessage();
            if (detail == null || detail.isBlank()) detail = error.getClass().getSimpleName();
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IOException(stage + ": " + detail, error);
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    private static void prepareAndStart() {
        List<CaptureDisplay> displays = captureDisplays();
        if (displays.isEmpty()) {
            state = State.ERROR;
            message = "Не удалось определить экран для записи";
            return;
        }
        CaptureDisplay display = displays.get(Math.min(selectedDisplayIndex(), displays.size() - 1));
        VideoEncoder cached = selectedEncoder;
        CaptureMode cachedCapture = selectedCaptureMode;
        if (cached != null && cachedCapture != null) {
            startProcess(display, cached, cachedCapture);
            return;
        }
        if (!encoderPreparing.compareAndSet(false, true)) return;
        state = State.INSTALLING;
        message = "Подбираю режим захвата и кодирования...";
        Thread probe = new Thread(() -> {
            CaptureMode captureMode = testDesktopDuplication(display)
                    ? CaptureMode.DESKTOP_DUPLICATION : CaptureMode.GDI;
            VideoEncoder encoder = chooseEncoder(display, captureMode);
            MinecraftExecutor.execute(() -> {
                encoderPreparing.set(false);
                selectedEncoder = encoder;
                selectedCaptureMode = captureMode;
                pendingDisplay = display;
                pendingEncoder = encoder;
                pendingCaptureMode = captureMode;
                armingTicks = 2;
                state = State.ARMING;
            });
        }, "nexium-recorder-encoder-check");
        probe.setDaemon(true);
        probe.start();
    }

    private static boolean testDesktopDuplication(CaptureDisplay display) {
        List<String> command = List.of(ffmpegExe().toString(), "-hide_banner", "-loglevel", "verbose",
                "-f", "lavfi", "-i", "ddagrab=output_idx=" + display.outputIndex() + ":framerate=60:draw_mouse=1",
                "-frames:v", "1", "-vf", "hwdownload,format=bgra", "-f", "null", "-");
        Process test = null;
        try {
            test = new ProcessBuilder(command).redirectErrorStream(true).start();
            Process active = test;
            ByteArrayOutputStream logBytes = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                try (InputStream stream = active.getInputStream()) { stream.transferTo(logBytes); }
                catch (IOException ignored) {}
            }, "nexium-recorder-capture-check-log");
            reader.setDaemon(true);
            reader.start();
            if (!test.waitFor(4L, TimeUnit.SECONDS)) {
                test.destroyForcibly();
                return false;
            }
            reader.join(500L);
            if (test.exitValue() != 0) return false;
            String log = logBytes.toString(StandardCharsets.UTF_8);
            java.util.regex.Matcher dimensions = java.util.regex.Pattern
                    .compile("(?i)opened dxgi output \\d+ with dimensions (\\d+)x(\\d+)").matcher(log);
            return dimensions.find()
                    && Integer.parseInt(dimensions.group(1)) == display.width()
                    && Integer.parseInt(dimensions.group(2)) == display.height();
        } catch (Exception ignored) {
            if (test != null) test.destroyForcibly();
            return false;
        }
    }

    private static VideoEncoder chooseEncoder(CaptureDisplay display, CaptureMode captureMode) {
        List<VideoEncoder> candidates = List.of(
                new VideoEncoder("NVENC", List.of("-c:v", "h264_nvenc", "-preset", "p1", "-tune", "ll",
                        "-rc", "constqp", "-qp", "20", "-bf", "0", "-rc-lookahead", "0",
                        "-spatial_aq", "0", "-temporal_aq", "0"), true, false),
                new VideoEncoder("AMF", List.of("-c:v", "h264_amf", "-quality", "speed", "-rc", "cqp",
                        "-qp_i", "18", "-qp_p", "20"), true, false),
                new VideoEncoder("Quick Sync", List.of("-c:v", "h264_qsv", "-preset", "veryfast",
                        "-global_quality", "19", "-look_ahead", "0"), true, false));
        for (VideoEncoder candidate : candidates) {
            if (captureMode == CaptureMode.DESKTOP_DUPLICATION && testEncoder(candidate, display, true)) {
                return new VideoEncoder(candidate.name(), candidate.options(), true, true);
            }
            CaptureDisplay downloadedDisplay = captureMode == CaptureMode.DESKTOP_DUPLICATION ? display : null;
            if (testEncoder(candidate, downloadedDisplay, false)) {
                return new VideoEncoder(candidate.name(), candidate.options(), candidate.hardware(), false);
            }
        }
        return new VideoEncoder("x264", List.of("-c:v", "libx264", "-preset", "ultrafast",
                "-crf", "20", "-threads", "0"), false, false);
    }

    private static boolean testEncoder(VideoEncoder encoder, CaptureDisplay display, boolean directFrames) {
        List<String> command = new ArrayList<>(List.of(ffmpegExe().toString(), "-hide_banner", "-loglevel", "error"));
        if (directFrames) {
            command.addAll(List.of("-f", "lavfi", "-i", "ddagrab=output_idx=" + display.outputIndex()
                    + ":framerate=30:draw_mouse=0", "-frames:v", "2", "-an"));
        } else if (display != null) {
            command.addAll(List.of("-f", "lavfi", "-i", "ddagrab=output_idx=" + display.outputIndex()
                    + ":framerate=30:draw_mouse=0", "-frames:v", "2", "-an",
                    "-vf", "hwdownload,format=bgra,scale=640:360:flags=fast_bilinear"));
        } else {
            command.addAll(List.of("-f", "lavfi", "-i", "color=c=black:s=320x240:r=30", "-frames:v", "2", "-an"));
        }
        command.addAll(encoder.options());
        if (!directFrames) command.addAll(List.of("-pix_fmt", "yuv420p"));
        command.addAll(List.of("-f", "null", "-"));
        Process test = null;
        try {
            test = new ProcessBuilder(command).redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!test.waitFor(4L, TimeUnit.SECONDS)) {
                test.destroyForcibly();
                return false;
            }
            return test.exitValue() == 0;
        } catch (Exception ignored) {
            if (test != null) test.destroyForcibly();
            return false;
        }
    }

    private static void startProcess(CaptureDisplay display, VideoEncoder encoder, CaptureMode captureMode) {
        try {
            long used = usedBytes();
            if (used >= LIMIT_BYTES) {
                state = State.ERROR; message = "Лимит 10 ГБ достигнут"; return;
            }
            String stamp = FILE_DATE.format(LocalDateTime.now());
            Path output = recordingsDir().resolve(stamp + ".mp4");
            boolean nativeHardwareFrames = captureMode == CaptureMode.DESKTOP_DUPLICATION
                    && encoder.hardware() && encoder.directFrames();
            double maxOutputWidth = encoder.hardware() ? 1600.0 : 1280.0;
            double maxOutputHeight = encoder.hardware() ? 900.0 : 720.0;
            double scale = nativeHardwareFrames ? 1.0
                    : Math.min(1.0, Math.min(maxOutputWidth / display.width(), maxOutputHeight / display.height()));
            int outputWidth = Math.max(2, ((int) Math.floor(display.width() * scale)) & ~1);
            int outputHeight = Math.max(2, ((int) Math.floor(display.height() * scale)) & ~1);
            String scaleFilter = "scale=" + outputWidth + ":" + outputHeight + ":flags=bilinear";
            String captureRate = Integer.toString(nativeHardwareFrames
                    ? Math.min(captureFps, display.width() <= 1920 && display.height() <= 1080 ? 60 : 30)
                    : (captureMode == CaptureMode.DESKTOP_DUPLICATION && encoder.hardware()
                    ? Math.min(captureFps, 60) : Math.min(captureFps, 30)));
            List<String> command = new ArrayList<>();
            command.add(ffmpegExe().toString());
            command.addAll(List.of("-hide_banner", "-loglevel", "error", "-y"));
            if (captureMode == CaptureMode.DESKTOP_DUPLICATION) {
                command.addAll(List.of("-f", "lavfi", "-i", "ddagrab=output_idx=" + display.outputIndex()
                        + ":framerate=" + captureRate + ":draw_mouse=1"));
            } else {
                command.addAll(List.of("-f", "gdigrab", "-framerate", captureRate, "-draw_mouse", "1",
                        "-offset_x", Integer.toString(display.x()), "-offset_y", Integer.toString(display.y()),
                        "-video_size", display.width() + "x" + display.height(), "-i", "desktop"));
            }
            if (!nativeHardwareFrames) {
                command.addAll(List.of("-vf", captureMode == CaptureMode.DESKTOP_DUPLICATION
                        ? "hwdownload,format=bgra," + scaleFilter : scaleFilter));
            }
            command.addAll(encoder.options());
            if (!nativeHardwareFrames) command.addAll(List.of("-pix_fmt", "yuv420p"));
            command.addAll(List.of("-r", captureRate, "-map", "0:v:0", "-an"));
            command.addAll(List.of("-movflags", "+faststart", output.toString()));
            ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
            process = builder.start();
            currentRecordingFps = Integer.parseInt(captureRate);
            lowerRecorderPriority(process, encoder.hardware());
            currentVideo = output;
            recordingStarted = System.currentTimeMillis();
            pausedAt = 0L;
            pausedTotal = 0L;
            state = State.RECORDING;
            message = "Идёт запись";
            Process active = process;
            Thread reader = new Thread(() -> {
                StringBuilder ffmpegOutput = new StringBuilder();
                try (var outputReader = active.inputReader(StandardCharsets.UTF_8)) {
                    String line;
                    while ((line = outputReader.readLine()) != null) {
                        ffmpegOutput.append(line).append(System.lineSeparator());
                        if (ffmpegOutput.length() > 65536) {
                            ffmpegOutput.delete(0, ffmpegOutput.length() - 65536);
                        }
                    }
                } catch (IOException error) {
                    ffmpegOutput.append("output read: ").append(error.getMessage());
                }
                int exitCode = -1;
                try { exitCode = active.waitFor(); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); }
                if (active == process) finishRecording(exitCode, ffmpegOutput.toString());
            }, "nexium-recorder-output");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception error) {
            state = State.ERROR;
            String detail = error.getMessage();
            if (detail == null || detail.isBlank()) detail = error.getClass().getSimpleName();
            if (detail.length() > 140) detail = detail.substring(0, 137) + "...";
            process = null;
            reportError("Ошибка запуска записи: " + detail,
                    "Nexium recorder failed to start\n" + exceptionDetails(error));
        }
    }

    private static void lowerRecorderPriority(Process recorder, boolean hardwareEncoder) {
        Pointer handle = null;
        try {
            NativeLibrary kernel = NativeLibrary.getInstance("kernel32");
            handle = kernel.getFunction("OpenProcess").invokePointer(new Object[]{0x0200, false, (int) recorder.pid()});
            if (Pointer.nativeValue(handle) != 0L) {
                kernel.getFunction("SetPriorityClass").invokeInt(new Object[]{handle, hardwareEncoder ? 0x00000020 : 0x00004000});
            }
        } catch (Throwable ignored) {
        } finally {
            if (handle != null && Pointer.nativeValue(handle) != 0L) {
                try { NativeLibrary.getInstance("kernel32").getFunction("CloseHandle").invokeInt(new Object[]{handle}); }
                catch (Throwable ignored) {}
            }
        }
    }

    public static synchronized void pauseOrResume() {
        Process active = process;
        if (active == null || !active.isAlive()) return;
        try {
            NativeLibrary ntdll = NativeLibrary.getInstance("ntdll");
            NativeLibrary kernel = NativeLibrary.getInstance("kernel32");
            Function open = kernel.getFunction("OpenProcess");
            Pointer handle = open.invokePointer(new Object[]{0x0800, false, (int) active.pid()});
            if (Pointer.nativeValue(handle) == 0L) throw new IllegalStateException("OpenProcess failed");
            try {
                if (state == State.RECORDING) {
                    int result = ntdll.getFunction("NtSuspendProcess").invokeInt(new Object[]{handle});
                    if (result != 0) throw new IllegalStateException("NtSuspendProcess failed");
                    pausedAt = System.currentTimeMillis();
                    state = State.PAUSED;
                    message = "Запись на паузе";
                } else if (state == State.PAUSED) {
                    int result = ntdll.getFunction("NtResumeProcess").invokeInt(new Object[]{handle});
                    if (result != 0) throw new IllegalStateException("NtResumeProcess failed");
                    pausedTotal += System.currentTimeMillis() - pausedAt;
                    pausedAt = 0L;
                    state = State.RECORDING;
                    message = "Идёт запись";
                }
            } finally {
                kernel.getFunction("CloseHandle").invokeInt(new Object[]{handle});
            }
        } catch (Throwable error) {
            message = "Не удалось изменить состояние записи";
        }
    }

    public static synchronized void stop() {
        Process active = process;
        if (active == null || !active.isAlive()) return;
        if (state == State.PAUSED) pauseOrResume();
        state = State.STOPPING;
        message = "Сохраняю запись...";
        try {
            active.getOutputStream().write("q\n".getBytes(StandardCharsets.UTF_8));
            active.getOutputStream().flush();
        } catch (IOException ignored) {
            active.destroy();
        }
    }

    private static synchronized void finishRecording(int exitCode, String ffmpegOutput) {
        Path video = currentVideo;
        process = null;
        currentVideo = null;
        if (video == null || !Files.isRegularFile(video) || fileSize(video) == 0L) {
            String summary = "Запись не сохранена (FFmpeg " + exitCode + ")";
            String diagnostic = "Nexium recorder: recording file was not created or is empty\n"
                    + "FFmpeg exit code: " + exitCode + "\n"
                    + "Output path: " + video + "\n"
                    + "FFmpeg output:\n" + (ffmpegOutput == null || ffmpegOutput.isBlank()
                    ? "(no FFmpeg diagnostic output)" : ffmpegOutput);
            reportError(summary, diagnostic);
            return;
        }
        if (exitCode != 0) {
            String summary = "FFmpeg завершился с кодом " + exitCode + "; файл может быть повреждён";
            String diagnostic = "Nexium recorder: FFmpeg exited with an error\n"
                    + "FFmpeg exit code: " + exitCode + "\n"
                    + "Output path: " + video + "\n"
                    + "File size: " + fileSize(video) + " bytes\n"
                    + "FFmpeg output:\n" + (ffmpegOutput == null || ffmpegOutput.isBlank()
                    ? "(no FFmpeg diagnostic output)" : ffmpegOutput);
            reportError(summary, diagnostic);
            return;
        }
        long duration = Math.max(0L, System.currentTimeMillis() - recordingStarted - pausedTotal
                - (pausedAt == 0L ? 0L : System.currentTimeMillis() - pausedAt));
        Path meta = video.resolveSibling(video.getFileName() + ".properties");
        try {
            java.util.Properties props = new java.util.Properties();
            props.setProperty("duration_ms", Long.toString(duration));
            props.setProperty("capture_fps", Integer.toString(currentRecordingFps));
            props.setProperty("created", Long.toString(Files.getLastModifiedTime(video).toMillis()));
            try (var out = Files.newOutputStream(meta)) { props.store(out, "Nexium recording"); }
        } catch (IOException ignored) {}
        state = State.IDLE;
        message = "Видео сохранено: " + video.getFileName();
        ensureThumbnail(video);
        RecorderPlayerScreen.warmupDecoder();
    }

    private static void reportError(String summary, String diagnostic) {
        state = State.ERROR;
        MinecraftExecutor.execute(() -> {
            try {
                net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(diagnostic);
                message = summary + " (подробности скопированы в буфер обмена)";
            } catch (Throwable clipboardError) {
                message = summary + " (не удалось скопировать подробности)";
            }
        });
    }

    private static String exceptionDetails(Throwable error) {
        java.io.StringWriter text = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(text));
        return text.toString();
    }

    public static void ensureThumbnail(Path video) {
        if (video == null || !Files.isRegularFile(video)) return;
        Path key = video.toAbsolutePath().normalize();
        Path thumb = thumbnail(video);
        if (Files.isRegularFile(thumb) && fileSize(thumb) > 0L) return;
        if (thumbnailsFailed.contains(key)) return;
        if (!thumbnailsInProgress.add(key)) return;
        Thread worker = new Thread(() -> createThumbnail(video, key), "nexium-recording-thumbnail");
        worker.setDaemon(true);
        worker.start();
    }

    public static void regenerateThumbnail(Path video) {
        if (video == null) return;
        Path key = video.toAbsolutePath().normalize();
        thumbnailsFailed.remove(key);
        try { Files.deleteIfExists(thumbnail(video)); } catch (IOException ignored) {}
        ensureThumbnail(video);
    }

    public static boolean thumbnailInProgress(Path video) {
        return video != null && thumbnailsInProgress.contains(video.toAbsolutePath().normalize());
    }

    public static boolean thumbnailFailed(Path video) {
        return video != null && thumbnailsFailed.contains(video.toAbsolutePath().normalize());
    }

    private static void createThumbnail(Path video, Path key) {
        Path thumb = thumbnail(video);
        Path temporary = thumb.resolveSibling(thumb.getFileName().toString().replace(".png", ".partial.png"));
        try {
            Files.deleteIfExists(temporary);
            Process ffmpeg = new ProcessBuilder(ffmpegExe().toString(), "-hide_banner", "-loglevel", "error", "-nostdin", "-y",
                    "-i", video.toString(), "-map", "0:v:0", "-frames:v", "1", "-update", "1", "-f", "image2",
                    "-vcodec", "png", temporary.toString()).redirectErrorStream(true).start();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Thread outputReader = new Thread(() -> {
                try (InputStream stream = ffmpeg.getInputStream()) { stream.transferTo(output); }
                catch (IOException ignored) {}
            }, "nexium-thumbnail-diagnostics");
            outputReader.setDaemon(true);
            outputReader.start();
            boolean ended = ffmpeg.waitFor(30, TimeUnit.SECONDS);
            if (!ended) ffmpeg.destroyForcibly();
            outputReader.join(1000L);
            int result = ended ? ffmpeg.exitValue() : -1;
            if (result == 0 && fileSize(temporary) > 0L) {
                Files.move(temporary, thumb, StandardCopyOption.REPLACE_EXISTING);
                thumbnailsFailed.remove(key);
            } else {
                thumbnailsFailed.add(key);
            }
        } catch (Exception ignored) {
            thumbnailsFailed.add(key);
        } finally {
            try { Files.deleteIfExists(temporary); } catch (IOException ignored) {}
            thumbnailsInProgress.remove(key);
        }
    }

    public static long usedBytes() {
        Path dir = recordingsDir();
        if (!Files.isDirectory(dir)) return 0L;
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp4"))
                    .mapToLong(RecorderService::fileSize).sum();
        } catch (IOException error) { return 0L; }
    }
    public static long limitBytes() { return LIMIT_BYTES; }
    public static long remainingBytes() { return Math.max(0L, LIMIT_BYTES - usedBytes()); }
    public static boolean warningVisible() { return remainingBytes() <= WARNING_BYTES; }
    public static List<Path> recordings() {
        Path dir = recordingsDir();
        if (!Files.isDirectory(dir)) return List.of();
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp4"))
                    .filter(p -> !p.equals(currentVideo))
                    .filter(p -> fileSize(p) > 0L)
                    .sorted((a,b) -> Long.compare(fileModified(b), fileModified(a))).toList();
        } catch (IOException error) { return List.of(); }
    }
    public static long durationMillis(Path video) {
        Path meta = video.resolveSibling(video.getFileName() + ".properties");
        if (!Files.isRegularFile(meta)) return 0L;
        try (var in = Files.newInputStream(meta)) {
            java.util.Properties p = new java.util.Properties(); p.load(in);
            return Long.parseLong(p.getProperty("duration_ms", "0"));
        } catch (Exception error) { return 0L; }
    }

    /** Return the exact constant output FPS used when this recording was encoded. */
    public static int recordingFps(Path video) {
        Path meta = video.resolveSibling(video.getFileName() + ".properties");
        if (!Files.isRegularFile(meta)) return 0;
        try (var in = Files.newInputStream(meta)) {
            java.util.Properties p = new java.util.Properties();
            p.load(in);
            int value = Integer.parseInt(p.getProperty("capture_fps", "0"));
            return value >= 1 && value <= 120 ? value : 0;
        } catch (Exception error) {
            return 0;
        }
    }
    public static Path thumbnail(Path video) {
        return video.resolveSibling(video.getFileName().toString().replaceFirst("(?i)\\.mp4$", ".preview.png"));
    }
    public static void delete(Path video) {
        try {
            Files.deleteIfExists(video);
            Files.deleteIfExists(thumbnail(video));
            Files.deleteIfExists(video.resolveSibling(video.getFileName().toString().replaceFirst("(?i)\\.mp4$", ".preview.jpg")));
            Files.deleteIfExists(video.resolveSibling(video.getFileName().toString().replaceFirst("(?i)\\.mp4$", ".jpg")));
            Files.deleteIfExists(video.resolveSibling(video.getFileName() + ".properties"));
            thumbnailsFailed.remove(video.toAbsolutePath().normalize());
        } catch (IOException ignored) {}
    }
    public static void open(Path video) {
        if (video == null) return;
        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(new RecorderPlayerScreen(mc.gui.screen(), video));
    }
    public static void openExternal(Path video) {
        if (video == null || !Files.isRegularFile(video)) return;
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) {
                new ProcessBuilder("cmd", "/c", "start", "", video.toAbsolutePath().toString()).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", video.toAbsolutePath().toString()).start();
            } else {
                new ProcessBuilder("xdg-open", video.toAbsolutePath().toString()).start();
            }
        } catch (IOException error) {
            message = "Не удалось открыть видео во внешнем плеере";
        }
    }
    public static String formatDuration(long millis) {
        long seconds = Math.max(0L, millis / 1000L);
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }
    public static String formatBytes(long bytes) { return String.format(Locale.ROOT, "%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0)); }
    private static long fileSize(Path path) { try { return Files.size(path); } catch (IOException e) { return 0L; } }
    private static long fileModified(Path path) { try { return Files.getLastModifiedTime(path).toMillis(); } catch (IOException e) { return 0L; } }
    private static boolean isWindows() { return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"); }

    private static final class MinecraftExecutor {
        static void execute(Runnable task) {
            net.minecraft.client.Minecraft.getInstance().execute(task);
        }
    }
}
