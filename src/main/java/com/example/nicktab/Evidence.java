package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

public final class Evidence {
    private static final long IMAGE_COPY_DELAY_MS = 5_000L;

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

        String text = buildText(
                ownNick(), ownRank(), parsed[0], parsed[3]
        );

        Thread worker = new Thread(() -> {
            if (!ClipboardUtil.copyText(text)) {
                Notifier.show("Не удалось скопировать текст");
                return;
            }

            Notifier.show("Текст скопирован");

            try {
                Thread.sleep(IMAGE_COPY_DELAY_MS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            }

            // Select the screenshot only after the delay, not when the command is typed.
            // This avoids capturing an older file while Minecraft is still writing a new one.
            if (copyLatestFreshScreenshot()) {
                Notifier.show("Скриншот скопирован");
            } else {
                Notifier.show("Не удалось найти или скопировать скриншот");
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
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");

        if (!Files.isDirectory(dir)) {
            return false;
        }

        long maxAge = Math.max(1, ModSettings.getEvidenceMaxAgeMinutes()) * 60_000L;
        long now = System.currentTimeMillis();

        try (Stream<Path> files = Files.list(dir)) {
            List<Path> candidates = files
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".png"))
                    .filter(Files::isRegularFile)
                    .sorted(Comparator
                            .comparingLong(Evidence::created)
                            .thenComparingLong(Evidence::modified)
                            .thenComparing(path -> path.getFileName().toString())
                            .reversed())
                    .toList();

            for (Path candidate : candidates) {
                long timestamp = Math.max(created(candidate), modified(candidate));
                if (timestamp <= 0L || now - timestamp > maxAge) {
                    continue;
                }

                // If the newest PNG is incomplete or unreadable, try the next newest one.
                if (ClipboardUtil.copyImage(candidate)) {
                    return true;
                }
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not list screenshots: " + error);
        }

        return false;
    }

    private static long created(Path path) {
        try {
            return Files.readAttributes(path, BasicFileAttributes.class)
                    .creationTime().toMillis();
        } catch (IOException | UnsupportedOperationException error) {
            return modified(path);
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
