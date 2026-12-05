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

/** After a punishment command: copies the newest screenshot together with a ready proof text. */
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
        String text = buildText(ownNick(), ownRank(), parsed[0], parsed[1]);
        Path screenshot = latestFreshScreenshot();

        Thread worker = new Thread(() -> copy(text, screenshot), "nicktab-evidence");
        worker.setDaemon(true);
        worker.start();
    }

    static String buildText(String own, String rank, String nick, String reason) {
        StringBuilder line = new StringBuilder(nick);
        if (reason != null && !reason.isBlank()) {
            line.append("+ ").append(reason.trim());
        }
        return own + "\n" + rank + "\n" + line + "\n\u043F\u0440\u0438\u043A\u0440\u0435\u043F\u0438\u043B";
    }

    private static void copy(String text, Path screenshot) {
        Minecraft mc = Minecraft.getInstance();
        boolean both = screenshot != null && ClipboardUtil.copyTextAndFile(text, screenshot);
        if (both) {
            Notifier.show("\u0414\u043E\u043A\u0430\u0437\u0430\u0442\u0435\u043B\u044C\u0441\u0442\u0432\u0430 \u0441\u043A\u043E\u043F\u0438\u0440\u043E\u0432\u0430\u043D\u044B: \u0441\u043A\u0440\u0438\u043D\u0448\u043E\u0442 + \u0442\u0435\u043A\u0441\u0442");
            return;
        }
        mc.execute(() -> mc.keyboardHandler.setClipboard(text));
        Notifier.show(screenshot == null
                ? "\u0421\u043A\u043E\u043F\u0438\u0440\u043E\u0432\u0430\u043D \u0442\u043E\u043B\u044C\u043A\u043E \u0442\u0435\u043A\u0441\u0442: \u0441\u0432\u0435\u0436\u0435\u0433\u043E \u0441\u043A\u0440\u0438\u043D\u0448\u043E\u0442\u0430 \u043D\u0435\u0442"
                : "\u0421\u043A\u043E\u043F\u0438\u0440\u043E\u0432\u0430\u043D \u0442\u043E\u043B\u044C\u043A\u043E \u0442\u0435\u043A\u0441\u0442: \u043D\u0435 \u0443\u0434\u0430\u043B\u043E\u0441\u044C \u0441\u043A\u043E\u043F\u0438\u0440\u043E\u0432\u0430\u0442\u044C \u0441\u043A\u0440\u0438\u043D\u0448\u043E\u0442");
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
            // fall back to the configured nickname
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
        for (String method : new String[] {"id", "getId"}) {
            try {
                return profile.getClass().getMethod(method).invoke(profile);
            } catch (Throwable ignored) {
                // try next accessor name
            }
        }
        return null;
    }

    private static Path latestFreshScreenshot() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        if (!Files.isDirectory(dir)) {
            return null;
        }
        long maxAgeMillis = ModSettings.getEvidenceMaxAgeMinutes() * 60_000L;
        try (Stream<Path> files = Files.list(dir)) {
            Path newest = files
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .max(Comparator.comparingLong(Evidence::modified))
                    .orElse(null);
            if (newest == null || System.currentTimeMillis() - modified(newest) > maxAgeMillis) {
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