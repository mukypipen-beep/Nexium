package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

public final class Evidence {
    private static final long SCREENSHOT_STABILITY_TIMEOUT_MS = 4_000L;
    private static final long SCREENSHOT_POLL_INTERVAL_MS = 250L;

    // Prevent the same screenshot from being copied again and again during one game session.
    private static volatile String lastCopiedScreenshotKey = "";

    private Evidence() {
    }

    public static void onCommand(String message) {
        if (!ModSettings.isEnabled() || !ModSettings.isEvidenceEnabled()) {
            return;
        }

        String[] parsed = PunishLog.parse(message);
        if (parsed == null) {
            return;
        }

        String templateText = buildText(
                ownNick(), ownRank(), parsed[0], parsed[3]
        );

        Thread worker = new Thread(() -> {
            // The screenshot is copied first so the following text copy does not replace it
            // before the user has had a chance to paste the image.
            boolean imageCopied = copyLatestFreshScreenshot();

            // The template is always copied last and remains in the clipboard.
            boolean textCopied = ClipboardUtil.copyText(templateText);

            if (textCopied && imageCopied) {
                Notifier.show("Шаблон скопирован");
            } else if (textCopied) {
                Notifier.show("Шаблон скопирован; скриншот не найден");
            } else if (imageCopied) {
                Notifier.show("Скриншот скопирован; не удалось скопировать шаблон");
            } else {
                Notifier.show("Не удалось скопировать шаблон и скриншот");
            }
        }, "nexium-evidence");
        worker.setDaemon(true);
        worker.start();
    }

    static String buildText(String own, String rank, String nick, String reason) {
        String template = ModSettings.getEvidenceTemplate();

        return template
                .replace("{ник}", safe(own))
                .replace("{ранг}", safe(rank))
                .replace("{нарушитель}", safe(nick))
                .replace("{причина}", safe(reason).trim());
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String ownNick() {
        Minecraft mc = Minecraft.getInstance();

        try {
            ClientPacketListener connection = mc.getConnection();

            if (mc.player != null && connection != null) {
                UUID me = mc.player.getUUID();

                for (PlayerInfo info : connection.getOnlinePlayers()) {
                    if (me.equals(profileId(info.getProfile()))) {
                        return info.getProfile().name();
                    }
                }
            }
        } catch (Throwable ignored) {
            // Use configured nickname as fallback.
        }

        return ModSettings.getModerNick();
    }

    private static String ownRank() {
        Minecraft mc = Minecraft.getInstance();

        try {
            ClientPacketListener connection = mc.getConnection();

            if (mc.player == null || connection == null) {
                return "";
            }

            UUID me = mc.player.getUUID();

            for (PlayerInfo info : connection.getOnlinePlayers()) {
                if (!me.equals(profileId(info.getProfile()))) {
                    continue;
                }

                Object display = info.getClass()
                        .getMethod("getTabListDisplayName")
                        .invoke(info);

                if (display == null) {
                    return "";
                }

                String displayText = (String) display.getClass()
                        .getMethod("getString")
                        .invoke(display);

                String nick = info.getProfile().name();
                int nickPosition = displayText.indexOf(nick);

                if (nickPosition <= 0) {
                    return "";
                }

                return displayText.substring(0, nickPosition).trim();
            }
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not detect server rank: "
                    + error.getClass().getSimpleName());
        }

        return "";
    }

    private static Object profileId(Object profile) {
        for (String method : new String[]{"id", "getId"}) {
            try {
                return profile.getClass().getMethod(method).invoke(profile);
            } catch (Throwable ignored) {
                // Try next accessor.
            }
        }

        return null;
    }

    private static boolean copyLatestFreshScreenshot() {
        Path screenshot = awaitStableLatestScreenshot();
        if (screenshot == null) {
            return false;
        }

        String key = screenshotKey(screenshot);
        if (key.isEmpty() || key.equals(lastCopiedScreenshotKey)) {
            return false;
        }

        if (!ClipboardUtil.copyImage(screenshot)) {
            return false;
        }

        lastCopiedScreenshotKey = key;
        return true;
    }

    private static Path awaitStableLatestScreenshot() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        if (!Files.isDirectory(dir)) {
            return null;
        }

        long maxAge = Math.max(1, ModSettings.getEvidenceMaxAgeMinutes()) * 60_000L;
        long deadline = System.currentTimeMillis() + SCREENSHOT_STABILITY_TIMEOUT_MS;

        Path previous = null;
        long previousSize = -1L;
        long previousModified = -1L;
        int stableObservations = 0;

        while (System.currentTimeMillis() <= deadline) {
            Path candidate = latestFreshScreenshot(dir, maxAge);

            if (candidate != null) {
                long size = fileSize(candidate);
                long modified = modified(candidate);

                if (candidate.equals(previous)
                        && size == previousSize
                        && modified == previousModified
                        && size > 0L) {
                    stableObservations++;
                    if (stableObservations >= 2) {
                        return candidate;
                    }
                } else {
                    previous = candidate;
                    previousSize = size;
                    previousModified = modified;
                    stableObservations = 0;
                }
            }

            try {
                Thread.sleep(SCREENSHOT_POLL_INTERVAL_MS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return null;
            }
        }

        // Do not fall back to an unstable file after the timeout.
        return null;
    }

    private static Path latestFreshScreenshot(Path dir, long maxAge) {
        long now = System.currentTimeMillis();

        try (Stream<Path> files = Files.list(dir)) {
            return files
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".png"))
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        long timestamp = modified(path);
                        return timestamp > 0L && now - timestamp <= maxAge;
                    })
                    // Last-modified time is more useful than creation time here:
                    // copied/restored files can have misleading creation timestamps.
                    .sorted(Comparator
                            .comparingLong(Evidence::modified)
                            .thenComparing(path -> path.getFileName().toString())
                            .reversed())
                    .findFirst()
                    .orElse(null);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not list screenshots: " + error);
            return null;
        }
    }

    private static String screenshotKey(Path path) {
        long size = fileSize(path);
        long modified = modified(path);
        if (size <= 0L || modified <= 0L) {
            return "";
        }
        return path.toAbsolutePath().normalize() + "|" + modified + "|" + size;
    }

    private static long fileSize(Path path) {
        try {
            return Files.size(path);
        } catch (IOException error) {
            return -1L;
        }
    }

    private static long modified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException error) {
            return 0L;
        }
    }
}
