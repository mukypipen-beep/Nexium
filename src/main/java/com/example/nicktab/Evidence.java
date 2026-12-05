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
                ownNick(), ownRank(), parsed[0], parsed[2], parsed[3]
        );
        Path screenshot = latestFreshScreenshot();
        String webhook = ModSettings.getDiscordWebhookUrl();

        Thread worker = new Thread(() -> {
            if (!webhook.isBlank()) {
                if (screenshot == null) {
                    ClipboardUtil.copyText(text);
                    Notifier.show("Свежий скриншот не найден. Текст скопирован; отправка в Discord отменена.");
                    return;
                }

                try {
                    DiscordWebhook.sendEvidence(webhook, text, screenshot);
                    Notifier.show("Доказательство отправлено в Discord.");
                } catch (Exception error) {
                    System.err.println("[Nexium] Discord evidence upload failed: "
                            + error.getClass().getSimpleName());
                    if (ClipboardUtil.copyTextAndFile(text, screenshot)) {
                        Notifier.show("Discord недоступен. Текст и скриншот скопированы — отправь вручную.");
                    } else {
                        Notifier.show("Не удалось отправить или скопировать доказательство.");
                    }
                }
                return;
            }

            if (ClipboardUtil.copyTextAndFile(text, screenshot)) {
                Notifier.show(screenshot == null
                        ? "Скриншот не найден. Текст доказательства скопирован."
                        : "Текст и скриншот скопированы. Вставь их в Discord.");
            } else {
                Notifier.show("Не удалось скопировать доказательство.");
            }
        }, "nexium-evidence");
        worker.setDaemon(true);
        worker.start();
    }

    static String buildText(String own, String rank, String nick,
                            String duration, String reason) {
        String template = ModSettings.getEvidenceTemplate();
        String safeDuration = duration == null || duration.isBlank()
                ? "без срока" : duration.trim();

        return template
                .replace("{ник}", safe(own))
                .replace("{ранг}", safe(rank))
                .replace("{нарушитель}", safe(nick))
                .replace("{срок}", safeDuration)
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

    private static Path latestFreshScreenshot() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");

        if (!Files.isDirectory(dir)) {
            return null;
        }

        long maxAge = Math.max(1, ModSettings.getEvidenceMaxAgeMinutes()) * 60_000L;

        try (Stream<Path> files = Files.list(dir)) {
            Path newest = files
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".png"))
                    .max(Comparator.comparingLong(Evidence::modified))
                    .orElse(null);

            if (newest == null
                    || System.currentTimeMillis() - modified(newest) > maxAge) {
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
