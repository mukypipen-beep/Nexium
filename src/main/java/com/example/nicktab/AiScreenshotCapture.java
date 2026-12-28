package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.io.IOException;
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

/** Uses Minecraft's own screenshot routine, but writes provisional images outside screenshots/. */
public final class AiScreenshotCapture {
    private static final Path ROOT = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-pending-evidence");
    private static final Map<Path, String> PARENT_TO_DETECTION = new ConcurrentHashMap<>();
    private static final String DISCARDED_CAPTURE = "__nexium_discarded_ai_capture__";

    private AiScreenshotCapture() {}

    public static boolean capture(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank()) return false;
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt)
                .toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
            PARENT_TO_DETECTION.put(directory, detectionId);
            Method grab = findGrabMethod();
            if (grab == null) {
                PARENT_TO_DETECTION.remove(directory);
                return false;
            }
            grab.setAccessible(true);
            @SuppressWarnings("unchecked")
            Consumer<Component> callback = ignored -> { };
            grab.invoke(null, directory.toFile(), callback);
            return true;
        } catch (Throwable error) {
            PARENT_TO_DETECTION.remove(directory);
            System.err.println("[Nexium] AI screenshot capture failed: "
                    + error.getClass().getSimpleName());
            return false;
        }
    }

    private static Method findGrabMethod() {
        for (Method method : Screenshot.class.getDeclaredMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (!method.getName().equals("grab") || !Modifier.isStatic(method.getModifiers())
                    || parameters.length != 2
                    || !File.class.isAssignableFrom(parameters[0])
                    || !Consumer.class.isAssignableFrom(parameters[1])) {
                continue;
            }
            return method;
        }
        return null;
    }

    /** True while an AI screenshot is being captured; the moderation overlay stays hidden. */
    public static boolean isCapturing() {
        return !PARENT_TO_DETECTION.isEmpty();
    }

    /** Cancels a timed-out attempt so a delayed PNG cannot enter the manual screenshot flow. */
    public static void cancelAttempt(String detectionId, int attempt) {
        if (detectionId == null || detectionId.isBlank() || attempt < 1) return;
        Path directory = ROOT.resolve(detectionId).resolve("attempt-" + attempt)
                .toAbsolutePath().normalize();
        PARENT_TO_DETECTION.remove(directory);
    }

    /** Called by ScreenshotRecorderMixin after Minecraft finishes writing the PNG. */
    public static String onScreenshotSaved(File file) {
        if (file == null) return null;
        Path parent = file.toPath().toAbsolutePath().normalize().getParent();
        if (parent == null) return null;
        // Screenshot.grab() writes into a "screenshots" child directory of the
        // supplied game-directory. Match the complete attempt directory rather
        // than its direct parent, otherwise valid AI captures are mistaken for
        // discarded captures and deleted by the mixin.
        Path filePath = file.toPath().toAbsolutePath().normalize();
        for (Map.Entry<Path, String> entry : PARENT_TO_DETECTION.entrySet()) {
            if (filePath.startsWith(entry.getKey())
                    && PARENT_TO_DETECTION.remove(entry.getKey(), entry.getValue())) {
                return entry.getValue();
            }
        }

        // A timed-out/rejected AI capture may finish after its mapping was removed.
        // Mark it as AI-owned so the manual screenshot clipboard/Webhook path is skipped.
        Path root = ROOT.toAbsolutePath().normalize();
        return parent.startsWith(root) ? DISCARDED_CAPTURE : null;
    }

    public static List<Path> saveConfirmed(String detectionId, List<Path> approvedScreenshots) throws IOException {
        if (detectionId == null || detectionId.isBlank() || approvedScreenshots == null
                || approvedScreenshots.isEmpty()) return List.of();
        Path source = ROOT.resolve(detectionId).toAbsolutePath().normalize();
        if (!Files.isDirectory(source)) return List.of();

        Path screenshots = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
        Files.createDirectories(screenshots);
        List<Path> sourceFiles = approvedScreenshots.stream()
                .filter(java.util.Objects::nonNull)
                .map(path -> path.toAbsolutePath().normalize())
                .filter(path -> path.startsWith(source) && Files.isRegularFile(path))
                .filter(path -> path.getFileName().toString()
                        .toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                .distinct()
                .sorted(Comparator.comparing(Path::toString))
                .toList();

        List<Path> saved = new ArrayList<>();
        int index = 1;
        for (Path file : sourceFiles) {
            Path target = screenshots.resolve("Nexium_Evidence_"
                    + System.currentTimeMillis() + "_" + index++ + ".png");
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

    public static void deleteAllPending() {
        deleteTree(ROOT);
        PARENT_TO_DETECTION.clear();
    }

    private static void deleteTree(Path path) {
        if (path == null || !Files.exists(path)) return;
        try (var stream = Files.walk(path)) {
            stream.sorted(Comparator.reverseOrder()).forEach(item -> {
                try { Files.deleteIfExists(item); }
                catch (IOException error) {
                    System.err.println("[Nexium] Could not delete temporary evidence: "
                            + error.getMessage());
                }
            });
        } catch (IOException error) {
            System.err.println("[Nexium] Could not clean temporary evidence: " + error.getMessage());
        }
    }
}
