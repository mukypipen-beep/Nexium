package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class AiScreenshotCapture {
    private static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("nicktab").resolve("ai-pending-evidence");
    private static final Map<Path, String> PARENT_TO_DETECTION = new ConcurrentHashMap<>();
    private static final Map<Path, EvidenceMetadata> METADATA = new ConcurrentHashMap<>();
    private static final String DISCARDED_CAPTURE = "__nexium_discarded_ai_capture__";
    private record EvidenceMetadata(String nickname, long timestamp, String reason, String transcript) {}
    private AiScreenshotCapture() {}

    public static boolean capture(String detectionId, int attempt, String nickname,
                                  long timestamp, String reason, String transcript) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1
                || transcript == null || transcript.isBlank()) return false;
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt).toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
            PARENT_TO_DETECTION.put(directory, detectionId);
            METADATA.put(directory, new EvidenceMetadata(
                    nickname == null ? "неизвестно" : nickname, timestamp,
                    reason == null || reason.isBlank() ? "не указана" : reason, transcript));
            Minecraft mc = Minecraft.getInstance();
            Object target = findRenderTarget(mc);
            Method grab = findGrabMethod(target);
            if (grab == null) {
                PARENT_TO_DETECTION.remove(directory);
                METADATA.remove(directory);
                System.err.println("[Nexium] No compatible Screenshot.grab method found.");
                return false;
            }
            Object[] args = buildArguments(grab.getParameterTypes(), directory.toFile(), target);
            if (args == null) {
                PARENT_TO_DETECTION.remove(directory);
                METADATA.remove(directory);
                System.err.println("[Nexium] Could not prepare Screenshot.grab arguments.");
                return false;
            }
            grab.setAccessible(true);
            grab.invoke(null, args);
            return true;
        } catch (Throwable error) {
            PARENT_TO_DETECTION.remove(directory);
            METADATA.remove(directory);
            System.err.println("[Nexium] AI screenshot capture failed: " + error.getClass().getSimpleName()
                    + ": " + error.getMessage());
            return false;
        }
    }

    private static Method findGrabMethod(Object target) {
        Method best = null;
        for (Method method : Screenshot.class.getDeclaredMethods()) {
            Class<?>[] types = method.getParameterTypes();
            if (!method.getName().equals("grab") || !Modifier.isStatic(method.getModifiers())
                    || types.length < 2 || types[0] != File.class
                    || !Consumer.class.isAssignableFrom(types[types.length - 1])) continue;
            if (buildArguments(types, new File("."), target) == null) continue;
            if (best == null || method.getParameterCount() > best.getParameterCount()) best = method;
        }
        return best;
    }

    private static Object[] buildArguments(Class<?>[] types, File directory, Object target) {
        Object[] args = new Object[types.length];
        int dimension = 0;
        int width = readDimension(target, true), height = readDimension(target, false);
        for (int i = 0; i < types.length; i++) {
            Class<?> type = types[i];
            if (i == 0 && type == File.class) args[i] = directory;
            else if (Consumer.class.isAssignableFrom(type)) args[i] = (Consumer<Component>) ignored -> {};
            else if (type == int.class || type == Integer.class) {
                int value = dimension++ == 0 ? width : height;
                if (value <= 0 || dimension > 2) return null;
                args[i] = value;
            } else if (target != null && type.isInstance(target)) args[i] = target;
            else return null;
        }
        return args;
    }

    private static Object findRenderTarget(Minecraft mc) {
        if (mc == null) return null;
        Object renderer = null;
        for (String name : List.of("getGameRenderer", "gameRenderer")) {
            try {
                Method method = mc.getClass().getMethod(name);
                if (method.getParameterCount() == 0) {
                    renderer = method.invoke(mc);
                    if (renderer != null) break;
                }
            } catch (ReflectiveOperationException ignored) {}
        }
        if (renderer == null) {
            for (Class<?> type = mc.getClass(); type != null && renderer == null; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (!field.getName().toLowerCase(java.util.Locale.ROOT).contains("gamerenderer")
                            && !field.getType().getSimpleName().contains("GameRenderer")) continue;
                    try {
                        field.setAccessible(true);
                        renderer = field.get(mc);
                        if (renderer != null) break;
                    } catch (ReflectiveOperationException | RuntimeException ignored) {}
                }
            }
        }
        if (renderer != null) {
            for (String name : List.of("mainRenderTarget", "getMainRenderTarget", "getFramebuffer", "getRenderTarget")) {
                try {
                    Method method = renderer.getClass().getMethod(name);
                    if (method.getParameterCount() == 0) {
                        Object value = method.invoke(renderer);
                        if (value != null) return value;
                    }
                } catch (ReflectiveOperationException ignored) {}
            }
        }
        for (String name : List.of("getMainRenderTarget", "getFramebuffer", "getRenderTarget")) {
            try {
                Method method = mc.getClass().getMethod(name);
                if (method.getParameterCount() == 0) {
                    Object value = method.invoke(mc);
                    if (value != null) return value;
                }
            } catch (ReflectiveOperationException ignored) {}
        }
        return null;
    }

    private static int readDimension(Object target, boolean width) {
        if (target == null) return -1;
        String getter = width ? "getWidth" : "getHeight";
        String fieldName = width ? "width" : "height";
        try {
            Object value = target.getClass().getMethod(getter).invoke(target);
            if (value instanceof Number n) return n.intValue();
        } catch (ReflectiveOperationException ignored) {}
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                Object value = field.get(target);
                if (value instanceof Number n) return n.intValue();
            } catch (ReflectiveOperationException ignored) {}
        }
        return -1;
    }

    /** Called by the screenshot mixin after Minecraft has written the original frame. */
    public static String onScreenshotSaved(File file) {
        if (file == null) return null;
        Path filePath = file.toPath().toAbsolutePath().normalize();
        Path parent = filePath.getParent();
        if (parent == null) return null;
        String detectionId = null;
        EvidenceMetadata metadata = null;
        for (Map.Entry<Path, String> entry : PARENT_TO_DETECTION.entrySet()) {
            if (filePath.startsWith(entry.getKey())
                    && PARENT_TO_DETECTION.remove(entry.getKey(), entry.getValue())) {
                detectionId = entry.getValue();
                metadata = METADATA.remove(entry.getKey());
                break;
            }
        }
        if (detectionId != null && metadata != null) {
            try {
                // Keep the original Minecraft screenshot unchanged; no Nexium evidence panel.
                Files.writeString(verificationMarker(filePath), "NEXIUM_SCREENSHOT_OK");
                return detectionId;
            } catch (IOException error) {
                System.err.println("[Nexium] Could not verify original AI screenshot: " + error.getMessage());
                try { Files.deleteIfExists(filePath); } catch (IOException ignored) {}
                return DISCARDED_CAPTURE;
            }
        }
        return parent.startsWith(ROOT.toAbsolutePath().normalize()) ? DISCARDED_CAPTURE : null;
    }

    private static void appendEvidencePanel(Path file, EvidenceMetadata metadata) throws IOException {
        BufferedImage original = ImageIO.read(file.toFile());
        if (original == null || original.getWidth() < 2 || original.getHeight() < 2) {
            throw new IOException("исходный PNG не читается");
        }
        int width = original.getWidth();
        List<String> lines = new ArrayList<>();
        lines.add("NEXIUM — ДОКАЗАТЕЛЬСТВО ИИ-МОДЕРАЦИИ");
        lines.add("Игрок: " + metadata.nickname());
        lines.add("Время сообщения: " + new SimpleDateFormat("dd.MM.yyyy HH:mm:ss").format(new Date(metadata.timestamp())));
        lines.add("Причина проверки: " + metadata.reason());
        lines.add("Переписка ниже — отдельная текстовая область, не часть игрового кадра:");
        lines.addAll(wrapTranscript(metadata.transcript(), Math.max(36, width / 13)));
        if (lines.size() > 34) {
            lines = new ArrayList<>(lines.subList(0, 33));
            lines.add("… контекст сокращён; исходные сообщения сохранены в памяти только для этой проверки");
        }
        int panelHeight = 34 + lines.size() * 25 + 18;
        BufferedImage combined = new BufferedImage(width, original.getHeight() + panelHeight, BufferedImage.TYPE_INT_ARGB);
        combined.setRGB(0, 0, width, original.getHeight(),
                original.getRGB(0, 0, width, original.getHeight(), null, 0, width), 0, width);
        Graphics2D g = combined.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(20, 27, 36));
            g.fillRect(0, original.getHeight(), width, panelHeight);
            g.setColor(new Color(83, 160, 218));
            g.fillRect(0, original.getHeight(), 5, panelHeight);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(14, Math.min(20, width / 70))));
            int y = original.getHeight() + 28;
            for (int i = 0; i < lines.size(); i++) {
                g.setColor(i == 0 ? new Color(120, 194, 255)
                        : (lines.get(i).startsWith("[НАРУШЕНИЕ]") ? new Color(255, 190, 115) : Color.WHITE));
                g.drawString(lines.get(i), 18, y);
                y += 25;
            }
        } finally {
            g.dispose();
        }

        Path temp = file.resolveSibling(file.getFileName() + ".composing.png");
        Path verified = verificationMarker(file);
        try {
            if (!ImageIO.write(combined, "PNG", temp.toFile())) throw new IOException("PNG writer недоступен");
            BufferedImage check = ImageIO.read(temp.toFile());
            if (check == null || check.getWidth() != width
                    || check.getHeight() != original.getHeight() + panelHeight) {
                throw new IOException("итоговый PNG не прошёл проверку размеров/чтения");
            }
            int[] sourceRow = new int[width];
            int[] resultRow = new int[width];
            for (int y = 0; y < original.getHeight(); y++) {
                original.getRGB(0, y, width, 1, sourceRow, 0, width);
                check.getRGB(0, y, width, 1, resultRow, 0, width);
                if (!java.util.Arrays.equals(sourceRow, resultRow)) {
                    throw new IOException("исходный игровой кадр изменился при сборке доказательства");
                }
            }
            if (!hasVisiblePanel(check, original.getHeight())) {
                throw new IOException("текстовая область доказательства пуста");
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            BufferedImage finalCheck = ImageIO.read(file.toFile());
            if (finalCheck == null || finalCheck.getWidth() != width
                    || finalCheck.getHeight() != original.getHeight() + panelHeight) {
                throw new IOException("не удалось повторно прочитать сохранённый PNG");
            }
            Files.writeString(verified, "NEXIUM_EVIDENCE_OK");
        } finally {
            Files.deleteIfExists(temp);
            if (!Files.exists(verified)) Files.deleteIfExists(verified);
        }
    }

    private static boolean hasVisiblePanel(BufferedImage image, int panelTop) {
        int background = image.getRGB(Math.min(10, image.getWidth() - 1), panelTop + 10);
        int different = 0;
        for (int y = panelTop + 18; y < image.getHeight(); y += 2) {
            for (int x = 18; x < image.getWidth(); x += 2) {
                if (image.getRGB(x, y) != background && ++different > 80) return true;
            }
        }
        return false;
    }

    private static List<String> wrapTranscript(String transcript, int maxChars) {
        List<String> result = new ArrayList<>();
        for (String sourceLine : transcript.split("\\R")) {
            StringBuilder line = new StringBuilder();
            for (String word : sourceLine.split("\\s+")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (candidate.length() <= maxChars) {
                    line.setLength(0);
                    line.append(candidate);
                } else {
                    if (!line.isEmpty()) result.add(line.toString());
                    line.setLength(0);
                    if (word.length() <= maxChars) line.append(word);
                    else {
                        for (int i = 0; i < word.length(); i += maxChars) {
                            result.add(word.substring(i, Math.min(word.length(), i + maxChars)));
                        }
                    }
                }
            }
            if (!line.isEmpty()) result.add(line.toString());
        }
        return result;
    }

    private static Path verificationMarker(Path png) {
        return png.resolveSibling(png.getFileName() + ".verified");
    }

    public static List<Path> findCompletedScreenshots(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1) return List.of();
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt).toAbsolutePath().normalize();
        if (!Files.isDirectory(directory)) return List.of();
        try (var stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                    .filter(path -> Files.isRegularFile(verificationMarker(path)))
                    .filter(path -> { try { BufferedImage image = ImageIO.read(path.toFile()); return image != null && image.getWidth() > 1 && image.getHeight() > 1; } catch (IOException e) { return false; } })
                    .sorted(Comparator.comparing(Path::toString)).toList();
        } catch (IOException error) {
            System.err.println("[Nexium] Could not inspect pending screenshot: " + error.getMessage());
            return List.of();
        }
    }

    public static boolean isCapturing() { return !PARENT_TO_DETECTION.isEmpty(); }

    public static void cancelAttempt(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1) return;
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt).toAbsolutePath().normalize();
        PARENT_TO_DETECTION.remove(directory);
        METADATA.remove(directory);
    }

    public static List<Path> saveConfirmed(String detectionId, List<Path> approvedScreenshots) throws IOException {
        if (detectionId == null || detectionId.isBlank() || approvedScreenshots == null
                || approvedScreenshots.isEmpty()) return List.of();
        Path source = ROOT.resolve(detectionId).toAbsolutePath().normalize();
        if (!Files.isDirectory(source)) return List.of();
        Path screenshots = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
        Files.createDirectories(screenshots);
        List<Path> sourceFiles = approvedScreenshots.stream().filter(java.util.Objects::nonNull)
                .map(path -> path.toAbsolutePath().normalize())
                .filter(path -> path.startsWith(source) && Files.isRegularFile(path))
                .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                .filter(path -> Files.isRegularFile(verificationMarker(path)))
                .distinct().sorted(Comparator.comparing(Path::toString)).toList();
        List<Path> saved = new ArrayList<>();
        int index = 1;
        for (Path file : sourceFiles) {
            Path target = screenshots.resolve("Nexium_Evidence_" + System.currentTimeMillis() + "_" + index++ + ".png");
            Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(verificationMarker(file));
            saved.add(target);
        }
        deleteTree(source);
        return List.copyOf(saved);
    }

    public static void delete(String detectionId) {
        if (detectionId == null || detectionId.isBlank()) return;
        deleteTree(ROOT.resolve(detectionId));
        PARENT_TO_DETECTION.entrySet().removeIf(entry -> entry.getValue().equals(detectionId));
        METADATA.keySet().removeIf(path -> !PARENT_TO_DETECTION.containsKey(path));
    }
    public static void deleteAllPending() { deleteTree(ROOT); PARENT_TO_DETECTION.clear(); METADATA.clear(); }

    private static void deleteTree(Path path) {
        if (path == null || !Files.exists(path)) return;
        try (var stream = Files.walk(path)) {
            stream.sorted(Comparator.reverseOrder()).forEach(item -> {
                try { Files.deleteIfExists(item); }
                catch (IOException error) { System.err.println("[Nexium] Could not delete temporary evidence: " + error.getMessage()); }
            });
        } catch (IOException error) {
            System.err.println("[Nexium] Could not clean temporary evidence: " + error.getMessage());
        }
    }
}
