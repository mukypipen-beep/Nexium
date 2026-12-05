package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Evidence {
    private static final long SCREENSHOT_STABILITY_TIMEOUT_MS = 4_000L;
    private static final long SCREENSHOT_POLL_INTERVAL_MS = 250L;
    private static final Pattern SERVER_PUNISHMENT = Pattern.compile(
            "(?iu)\\b(?:временно\\s+)?(?:замутил|замутила|забанил|забанила|"
                    + "заблокировал|заблокировала|кикнул|кикнула)\\s+"
                    + "([A-Za-z0-9_]{1,16})\\s+по причине\\s+"
                    + "(.+?)(?:\\s+на\\s+\\d+\\s+.+)?\\s*$"
    );

    private static volatile Path latestScreenshot;
    private static volatile long latestScreenshotDetectedAt;

    private Evidence() {
    }

    public static void startScreenshotWatcher() {
        Thread watcher = new Thread(Evidence::watchScreenshots, "nexium-screenshot-watcher");
        watcher.setDaemon(true);
        watcher.start();
    }

    /**
     * Receives the server's rich chat notification. Only the offender and reason
     * are read from this message; moderator identity and rank come from the tab list.
     */
    public static void onServerMessage(String message) {
        if (!ModSettings.isEnabled() || !ModSettings.isEvidenceEnabled()
                || message == null || message.isBlank()) {
            return;
        }

        Matcher matcher = SERVER_PUNISHMENT.matcher(message);
        if (!matcher.find()) {
            return;
        }

        String offender = matcher.group(1).trim();
        String reason = matcher.group(2).trim();
        if (reason.isEmpty()) {
            return;
        }

        String templateText = buildText(ownNick(), ownRank(), offender, reason);
        Path screenshot = latestScreenshot;

        Thread worker = new Thread(() -> {
            boolean imageCopied = copyTrackedScreenshot(screenshot);
            boolean textCopied = ClipboardUtil.copyText(templateText);

            if (textCopied && imageCopied) {
                Notifier.show("Шаблон и скриншот скопированы");
            } else if (textCopied) {
                Notifier.show("Шаблон скопирован; свежий скриншот не найден");
            } else if (imageCopied) {
                Notifier.show("Скриншот скопирован; ошибка копирования шаблона");
            } else {
                Notifier.show("Не удалось скопировать шаблон и скриншот");
            }
        }, "nexium-evidence");
        worker.setDaemon(true);
        worker.start();
    }

    static String buildText(String own, String rank, String nick, String reason) {
        return ModSettings.getEvidenceTemplate()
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
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not detect moderator nickname: " + error);
        }

        return mc.player == null ? "" : mc.player.getName().getString();
    }

    /**
     * The prefix in this player's server-provided tab-list display name is the
     * rank. No violation counters or punishment-notification hover text are used.
     */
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

                return displayText.substring(0, nickPosition)
                        .replaceAll("[\\s:|]+$", "")
                        .trim();
            }
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not detect server moderator rank: "
                    + error.getClass().getSimpleName());
        }
        return "";
    }

    private static Object profileId(Object profile) {
        for (String method : new String[]{"id", "getId"}) {
            try {
                return profile.getClass().getMethod(method).invoke(profile);
            } catch (Throwable ignored) {
                // Try the next accessor.
            }
        }
        return null;
    }

    private static void watchScreenshots() {
        Path directory = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Files.createDirectories(directory);
                try (WatchService watcher = directory.getFileSystem().newWatchService()) {
                    directory.register(watcher,
                            StandardWatchEventKinds.ENTRY_CREATE,
                            StandardWatchEventKinds.ENTRY_MODIFY);

                    while (!Thread.currentThread().isInterrupted()) {
                        WatchKey key = watcher.poll(1, TimeUnit.SECONDS);
                        if (key == null) {
                            continue;
                        }

                        for (WatchEvent<?> event : key.pollEvents()) {
                            if (event.kind() == StandardWatchEventKinds.OVERFLOW
                                    || !(event.context() instanceof Path name)) {
                                continue;
                            }

                            if (name.getFileName().toString()
                                    .toLowerCase(Locale.ROOT).endsWith(".png")) {
                                Path candidate = directory.resolve(name);
                                if (Files.isRegularFile(candidate)) {
                                    latestScreenshot = candidate;
                                    latestScreenshotDetectedAt = System.currentTimeMillis();
                                }
                            }
                        }

                        if (!key.reset()) {
                            break;
                        }
                    }
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            } catch (Throwable error) {
                System.err.println("[Nexium] Screenshot watcher error: " + error);
                try {
                    Thread.sleep(1_000L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static boolean copyTrackedScreenshot(Path screenshot) {
        if (screenshot == null) {
            return false;
        }

        long maxAge = Math.max(1, ModSettings.getEvidenceMaxAgeMinutes()) * 60_000L;
        long detectedAt = latestScreenshotDetectedAt;
        if (detectedAt <= 0L || System.currentTimeMillis() - detectedAt > maxAge) {
            return false;
        }

        long deadline = System.currentTimeMillis() + SCREENSHOT_STABILITY_TIMEOUT_MS;
        long previousSize = -1L;
        long previousModified = -1L;
        int stableObservations = 0;

        while (System.currentTimeMillis() <= deadline) {
            try {
                if (!Files.isRegularFile(screenshot)) {
                    return false;
                }

                long size = Files.size(screenshot);
                long modified = Files.getLastModifiedTime(screenshot).toMillis();
                if (size > 0L && size == previousSize && modified == previousModified) {
                    stableObservations++;
                    if (stableObservations >= 2) {
                        return ClipboardUtil.copyImage(screenshot);
                    }
                } else {
                    previousSize = size;
                    previousModified = modified;
                    stableObservations = 0;
                }

                Thread.sleep(SCREENSHOT_POLL_INTERVAL_MS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return false;
            } catch (IOException error) {
                System.err.println("[Nexium] Could not read latest screenshot: " + error);
                return false;
            }
        }

        return false;
    }
}
