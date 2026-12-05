package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

public final class Evidence {
    private static final long SCREENSHOT_MAX_AGE = 10 * 60_000L;
    private static final long TEXT_COPY_DELAY = 10_000L;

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

        String text = buildText(ownNick(), ownRank(), parsed[0], parsed[3]);
        Path screenshot = latestFreshScreenshot();

        Thread worker = new Thread(
                () -> copy(text, screenshot),
                "nicktab-evidence"
        );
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

    private static void copy(String text, Path screenshot) {
        Minecraft mc = Minecraft.getInstance();

        if (screenshot != null && ClipboardUtil.copyFile(screenshot)) {
            Notifier.show("Скриншот скопирован. Вставь его в Discord — через 5 секунд скопируется текст.");

            try {
                Thread.sleep(TEXT_COPY_DELAY);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        } else {
            Notifier.show(screenshot == null
                    ? "Свежий скриншот не найден. Копирую только текст."
                    : "Не удалось скопировать скриншот. Копирую только текст.");
        }

        if (ClipboardUtil.copyText(text)) {
            Notifier.show("Текст доказательства скопирован.");
        } else {
            mc.execute(() -> mc.keyboardHandler.setClipboard(text));
            Notifier.show("Текст скопирован через Minecraft.");
        }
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
            System.err.println("[NickTab] Could not detect server rank: " + error.getMessage());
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

    private static Path latestFreshScreenshot() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");

        if (!Files.isDirectory(dir)) {
            return null;
        }

        try (Stream<Path> files = Files.list(dir)) {
            Path newest = files
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".png"))
                    .max(Comparator.comparingLong(Evidence::modified))
                    .orElse(null);

            if (newest == null
                    || System.currentTimeMillis() - modified(newest) > SCREENSHOT_MAX_AGE) {
                return null;
            }

            return newest;
        } catch (IOException error) {
            return null;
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