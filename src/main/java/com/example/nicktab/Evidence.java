package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.lang.reflect.Method;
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
import java.util.stream.Stream;

public final class Evidence {
    private static final long SCREENSHOT_STABILITY_TIMEOUT_MS = 5_000L;
    private static final long SCREENSHOT_POLL_INTERVAL_MS = 250L;

    private static final Pattern SERVER_PUNISHMENT = Pattern.compile(
            "(?iu)(?:временно\\s+)?(?:замутил|замутила|забанил|забанила|"
                    + "заблокировал|заблокировала|кикнул|кикнула)\\s+"
                    + "([A-Za-z0-9_]{1,16})\\s+по\\s+причине\\s+(.+)$"
    );
    private static final Pattern TRAILING_DURATION = Pattern.compile(
            "(?iu)\\s+на\\s+\\d+\\s+\\S+(?:\\s+\\S+)*\\s*$"
    );

    private record Screenshot(Path path, long modifiedAt) {}

    private static volatile Screenshot latestScreenshot;

    private Evidence() {
    }

    public static void startScreenshotWatcher() {
        Thread watcher = new Thread(Evidence::watchScreenshots, "nexium-screenshot-watcher");
        watcher.setDaemon(true);
        watcher.start();
    }

    /**
     * Reads only the offender and reason from the server's punishment message.
     * Moderator name and rank are independently read from the local player's
     * server-supplied profile and scoreboard team.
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
        Matcher duration = TRAILING_DURATION.matcher(reason);
        if (duration.find()) {
            reason = reason.substring(0, duration.start()).trim();
        }

        if (offender.isEmpty() || reason.isEmpty()) {
            Notifier.show("Не удалось прочитать ник нарушителя или причину");
            return;
        }

        String moderator = ownNick();
        String rank = ownRank();
        if (moderator.isBlank()) {
            Notifier.show("Не удалось получить ник модератора с сервера");
            return;
        }
        boolean rankMissing = rank.isBlank();
        String templateText = buildText(moderator, rank, offender, reason);
        Screenshot screenshot = findLatestFreshScreenshot();

        Thread worker = new Thread(() -> {
            boolean imageCopied = copyTrackedScreenshot(screenshot);
            boolean textCopied = ClipboardUtil.copyText(templateText);

            if (textCopied && imageCopied) {
                Notifier.show(rankMissing
                        ? "Скопировано; ранг не найден в данных сервера"
                        : "Шаблон и скриншот скопированы");
            } else if (textCopied) {
                Notifier.show(rankMissing
                        ? "Текст скопирован; скриншот не найден; ранг не найден"
                        : "Шаблон скопирован; свежий скриншот не найден");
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
        if (mc.player == null) {
            return "";
        }

        try {
            ClientPacketListener connection = mc.getConnection();
            if (connection != null) {
                UUID me = mc.player.getUUID();
                for (PlayerInfo info : connection.getOnlinePlayers()) {
                    if (me.equals(profileId(info.getProfile()))) {
                        String name = info.getProfile().name();
                        if (name != null && !name.isBlank()) {
                            return name;
                        }
                    }
                }
            }
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not detect moderator nickname: " + error);
        }

        return mc.player.getName().getString();
    }

    /**
     * The rank is not the violation counter shown in a hover tooltip.
     * Prefer the server-provided tab-list display prefix, then fall back to
     * the player's scoreboard team prefix, which is how many servers provide ranks.
     */
    private static String ownRank() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return "";
        }

        String nick = ownNick();
        try {
            ClientPacketListener connection = mc.getConnection();
            UUID me = mc.player.getUUID();

            for (PlayerInfo info : connection.getOnlinePlayers()) {
                if (!me.equals(profileId(info.getProfile()))) {
                    continue;
                }

                Object display = invokeNoArg(info, "getTabListDisplayName", "getDisplayName");
                String displayText = componentText(display);
                if (!displayText.isBlank()) {
                    int nickPosition = displayText.indexOf(nick);
                    if (nickPosition > 0) {
                        String prefix = cleanRank(displayText.substring(0, nickPosition));
                        if (!prefix.isBlank()) {
                            return prefix;
                        }
                    }
                }
                break;
            }
        } catch (Throwable error) {
            System.err.println("[Nexium] Tab-list display-name lookup failed: " + error);
        }

        try {
            Object team = invokeNoArg(mc.player, "getTeam");
            if (team == null && mc.level != null) {
                Object scoreboard = invokeNoArg(mc.level, "getScoreboard");
                team = invokeOneStringArg(scoreboard, nick,
                        "getPlayersTeam", "getPlayerTeam");
            }

            Object prefix = invokeNoArg(team, "getPlayerPrefix", "getPrefix");
            String rank = cleanRank(componentText(prefix));
            if (!rank.isBlank()) {
                return rank;
            }
        } catch (Throwable error) {
            System.err.println("[Nexium] Scoreboard rank lookup failed: " + error);
        }

        return "";
    }

    private static String cleanRank(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("[\\s:|]+$", "").trim();
    }

    private static String componentText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Component component) {
            return component.getString().trim();
        }
        return value instanceof String string ? string.trim() : "";
    }

    private static Object invokeNoArg(Object target, String... names) {
        if (target == null) {
            return null;
        }
        for (String name : names) {
            try {
                Method method = target.getClass().getMethod(name);
                return method.invoke(target);
            } catch (Throwable ignored) {
                // Try the next mapped/API accessor.
            }
        }
        return null;
    }

    private static Object invokeOneStringArg(Object target, String value, String... names) {
        if (target == null || value == null) {
            return null;
        }
        for (String name : names) {
            for (Method method : target.getClass().getMethods()) {
                if (!method.getName().equals(name)
                        || method.getParameterCount() != 1
                        || method.getParameterTypes()[0] != String.class) {
                    continue;
                }
                try {
                    return method.invoke(target, value);
                } catch (Throwable ignored) {
                    // Try another candidate.
                }
            }
        }
        return null;
    }

    private static Object profileId(Object profile) {
        return invokeNoArg(profile, "id", "getId");
    }

    private static void watchScreenshots() {
        Path directory = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Files.createDirectories(directory);
                refreshLatestScreenshot(directory);

                try (WatchService watcher = directory.getFileSystem().newWatchService()) {
                    directory.register(watcher,
                            StandardWatchEventKinds.ENTRY_CREATE,
                            StandardWatchEventKinds.ENTRY_MODIFY);

                    while (!Thread.currentThread().isInterrupted()) {
                        WatchKey key = watcher.poll(1, TimeUnit.SECONDS);
                        if (key == null) {
                            continue;
                        }

                        boolean refreshAll = false;
                        for (WatchEvent<?> event : key.pollEvents()) {
                            if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                                refreshAll = true;
                                continue;
                            }
                            if (!(event.context() instanceof Path name)
                                    || !name.getFileName().toString()
                                    .toLowerCase(Locale.ROOT).endsWith(".png")) {
                                continue;
                            }

                            Path candidate = directory.resolve(name);
                            updateLatestScreenshot(candidate);
                        }

                        if (refreshAll) {
                            refreshLatestScreenshot(directory);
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

    private static void refreshLatestScreenshot(Path directory) {
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".png"))
                    .forEach(Evidence::updateLatestScreenshot);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not scan screenshots: " + error);
        }
    }

    private static void updateLatestScreenshot(Path path) {
        try {
            if (!Files.isRegularFile(path)) {
                return;
            }
            long modified = Files.getLastModifiedTime(path).toMillis();
            Screenshot current = latestScreenshot;
            if (current == null || modified > current.modifiedAt()
                    || (modified == current.modifiedAt()
                    && path.getFileName().toString()
                    .compareTo(current.path().getFileName().toString()) > 0)) {
                latestScreenshot = new Screenshot(path, modified);
            }
        } catch (IOException ignored) {
            // The screenshot may still be in the process of being created.
        }
    }

    private static Screenshot findLatestFreshScreenshot() {
        Path directory = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        long maxAge = Math.max(1, ModSettings.getEvidenceMaxAgeMinutes()) * 60_000L;
        long now = System.currentTimeMillis();
        Screenshot newest = null;

        try (Stream<Path> files = Files.list(directory)) {
            newest = files.filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".png"))
                    .map(path -> {
                        try {
                            return new Screenshot(path, Files.getLastModifiedTime(path).toMillis());
                        } catch (IOException ignored) {
                            return null;
                        }
                    })
                    .filter(item -> item != null && now - item.modifiedAt() >= -5_000L
                            && now - item.modifiedAt() <= maxAge)
                    .max((a, b) -> {
                        int byTime = Long.compare(a.modifiedAt(), b.modifiedAt());
                        if (byTime != 0) {
                            return byTime;
                        }
                        return a.path().getFileName().toString()
                                .compareTo(b.path().getFileName().toString());
                    })
                    .orElse(null);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not find a fresh screenshot: " + error);
        }

        Screenshot tracked = latestScreenshot;
        if (tracked != null && now - tracked.modifiedAt() >= -5_000L
                && now - tracked.modifiedAt() <= maxAge
                && (newest == null || tracked.modifiedAt() > newest.modifiedAt())) {
            newest = tracked;
        }
        return newest;
    }

    private static boolean copyTrackedScreenshot(Screenshot screenshot) {
        if (screenshot == null) {
            return false;
        }

        long maxAge = Math.max(1, ModSettings.getEvidenceMaxAgeMinutes()) * 60_000L;
        long deadline = System.currentTimeMillis() + SCREENSHOT_STABILITY_TIMEOUT_MS;
        long previousSize = -1L;
        long previousModified = -1L;
        int stableObservations = 0;

        while (System.currentTimeMillis() <= deadline) {
            try {
                if (!Files.isRegularFile(screenshot.path())) {
                    return false;
                }

                long size = Files.size(screenshot.path());
                long modified = Files.getLastModifiedTime(screenshot.path()).toMillis();
                long age = System.currentTimeMillis() - modified;
                if (age > maxAge || age < -5_000L) {
                    return false;
                }

                if (size > 0L && size == previousSize && modified == previousModified) {
                    stableObservations++;
                    if (stableObservations >= 2) {
                        return ClipboardUtil.copyImage(screenshot.path());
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
