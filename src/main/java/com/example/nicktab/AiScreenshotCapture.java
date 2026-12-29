package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class AiScreenshotCapture {
    private static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("nicktab").resolve("ai-pending-evidence");
    private static final Map<Path, String> PARENT_TO_DETECTION = new ConcurrentHashMap<>();
    private static final String DISCARDED_CAPTURE = "__nexium_discarded_ai_capture__";
    private AiScreenshotCapture() {}

    public static boolean capture(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1) return false;
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt).toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
            PARENT_TO_DETECTION.put(directory, detectionId);
            Minecraft mc = Minecraft.getInstance();
            Object target = findRenderTarget(mc);
            Method grab = findGrabMethod(target);
            if (grab == null) {
                PARENT_TO_DETECTION.remove(directory);
                System.err.println("[Nexium] No compatible Screenshot.grab method found.");
                return false;
            }
            Object[] args = buildArguments(grab.getParameterTypes(), directory.toFile(), target);
            if (args == null) {
                PARENT_TO_DETECTION.remove(directory);
                System.err.println("[Nexium] Could not prepare Screenshot.grab arguments.");
                return false;
            }
            grab.setAccessible(true);
            grab.invoke(null, args);
            return true;
        } catch (Throwable error) {
            PARENT_TO_DETECTION.remove(directory);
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

        // In Minecraft 26.2 the main RenderTarget belongs to GameRenderer,
        // not Minecraft. Resolve the renderer first, then ask it for its target.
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

        // Compatibility fallback for versions exposing the target directly on Minecraft.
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

    public static List<Path> findCompletedScreenshots(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1) return List.of();
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt).toAbsolutePath().normalize();
        if (!Files.isDirectory(directory)) return List.of();
        try (var stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                    .filter(path -> { try { return Files.size(path) > 0; } catch (IOException e) { return false; } })
                    .sorted(Comparator.comparing(Path::toString)).toList();
        } catch (IOException error) {
            System.err.println("[Nexium] Could not inspect pending screenshot: " + error.getMessage());
            return List.of();
        }
    }

    public static boolean isCapturing() { return !PARENT_TO_DETECTION.isEmpty(); }

    public static void cancelAttempt(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1) return;
        PARENT_TO_DETECTION.remove(ROOT.resolve(detectionId).resolve("attempt-" + attempt)
                .toAbsolutePath().normalize());
    }

    public static String onScreenshotSaved(File file) {
        if (file == null) return null;
        Path filePath = file.toPath().toAbsolutePath().normalize();
        Path parent = filePath.getParent();
        if (parent == null) return null;
        for (Map.Entry<Path, String> entry : PARENT_TO_DETECTION.entrySet()) {
            if (filePath.startsWith(entry.getKey())
                    && PARENT_TO_DETECTION.remove(entry.getKey(), entry.getValue())) return entry.getValue();
        }
        return parent.startsWith(ROOT.toAbsolutePath().normalize()) ? DISCARDED_CAPTURE : null;
    }

    public static List<Path> saveConfirmed(String detectionId, List<Path> approvedScreenshots) throws IOException {
        if (detectionId == null || detectionId.isBlank() || approvedScreenshots == null
                || approvedScreenshots.isEmpty()) return List.of();
        Path source = ROOT.resolve(detectionId).toAbsolutePath().normalize();
        if (!Files.isDirectory(source)) return List.of();
        Path screenshots = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
        Files.createDirectories(screenshots);
        List<Path> sourceFiles = approvedScreenshots.stream().filter(java.util.Objects::nonNull)
                .map(path -> path.toAbsolutePath().normalize()).filter(path -> path.startsWith(source) && Files.isRegularFile(path))
                .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                .distinct().sorted(Comparator.comparing(Path::toString)).toList();
        List<Path> saved = new ArrayList<>();
        int index = 1;
        for (Path file : sourceFiles) {
            Path target = screenshots.resolve("Nexium_Evidence_" + System.currentTimeMillis() + "_" + index++ + ".png");
            Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
            saved.add(target);
        }
        deleteTree(source);
        return List.copyOf(saved);
    }

    public static void delete(String detectionId) {
        if (detectionId == null || detectionId.isBlank()) return;
        deleteTree(ROOT.resolve(detectionId));
        PARENT_TO_DETECTION.entrySet().removeIf(entry -> entry.getValue().equals(detectionId));
    }
    public static void deleteAllPending() { deleteTree(ROOT); PARENT_TO_DETECTION.clear(); }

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
