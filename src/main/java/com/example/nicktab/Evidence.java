package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class Evidence {
    private static volatile Path latestScreenshot;
    private static volatile long latestScreenshotAt;

    private Evidence() {
    }

    /** Remembers the newest screenshot for the configured evidence window. */
    public static void recordScreenshot(Path file) {
        if (file == null || !file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) {
            return;
        }
        latestScreenshot = file.toAbsolutePath().normalize();
        latestScreenshotAt = System.currentTimeMillis();
    }

    private static Path recentScreenshot() {
        Path file = latestScreenshot;
        long capturedAt = latestScreenshotAt;
        long maxAge = ModSettings.getEvidenceMaxAgeMinutes() * 60_000L;
        if (file == null || capturedAt <= 0L || System.currentTimeMillis() - capturedAt > maxAge
                || !Files.isRegularFile(file)) {
            return null;
        }
        return file;
    }

    /**
     * Called locally as soon as the player submits a command.
     * Parsing the outgoing command avoids waiting for a server response.
     */
    public static void onCommand(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (!ModSettings.isEnabled() || mc == null) {
            return;
        }

        boolean singleplayer = mc.hasSingleplayerServer();
        if (singleplayer
                ? !ModSettings.isEvidenceSingleplayerEnabled()
                : !ModSettings.isEvidenceServerEnabled()) {
            return;
        }

        String[] parsed = PunishLog.parse(message);
        if (parsed == null) {
            return;
        }

        String moderator = ownNick();
        String rank = ownRank(moderator);
        String text = buildText(moderator, rank, parsed[0], parsed[3]);

        if (ClipboardUtil.copyText(text)) {
            Notifier.show("Текст доказательства скопирован.");
        } else {
            try {
                mc.execute(() -> mc.keyboardHandler.setClipboard(text));
                Notifier.show("Текст скопирован через Minecraft.");
            } catch (Throwable error) {
                System.err.println("[Nexium] Minecraft clipboard fallback failed: " + error);
                Notifier.show("Не удалось скопировать текст.");
            }
        }

        String webhook = ModSettings.getDiscordWebhookUrl();
        if (webhook.isBlank()) {
            return;
        }

        Path screenshot = recentScreenshot();
        Thread worker = new Thread(() -> {
            boolean imageSent = false;
            boolean textSent = false;

            // Keep the two Discord messages separate, but send the screenshot first.
            if (screenshot != null) {
                try {
                    DiscordWebhook.sendImage(webhook, screenshot);
                    imageSent = true;
                } catch (Exception error) {
                    System.err.println("[Nexium] Discord evidence image send failed: "
                            + error.getClass().getSimpleName());
                }
            }

            try {
                DiscordWebhook.sendText(webhook, text);
                textSent = true;
                // Store a manual punishment example only after its webhook report was sent.
                AiModerationService.recordManualPunishmentReport(parsed);
            } catch (Exception error) {
                System.err.println("[Nexium] Discord evidence text send failed: "
                        + error.getClass().getSimpleName());
            }

            final String result;
            if (screenshot == null) {
                result = textSent
                        ? "Discord: отправлен только текст (скриншот не найден)."
                        : "Discord: не удалось отправить текст.";
            } else if (imageSent && textSent) {
                result = "Discord: скриншот и текст отправлены.";
            } else if (imageSent) {
                result = "Discord: скриншот отправлен, текст — нет.";
            } else if (textSent) {
                result = "Discord: текст отправлен, скриншот — нет.";
            } else {
                result = "Discord: не удалось отправить скриншот и текст.";
            }
            mc.execute(() -> Notifier.show(result));
        }, "nexium-discord-evidence");
        worker.setDaemon(true);
        worker.start();
    }


    /**
     * AI-only evidence path. It deliberately does not touch the clipboard or the
     * existing manual command hook. The caller invokes it only after the client
     * has submitted an automatically generated /tempmute command.
     */
    public static void onAiModerationCommand(String command, java.util.List<Path> screenshots) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || command == null) return;

        String[] parsed = PunishLog.parse(command);
        if (parsed == null) return;

        String webhook = ModSettings.getDiscordWebhookUrl();
        if (webhook == null || webhook.isBlank()) return;

        String text = buildText(ownNick(), ownRank(ownNick()), parsed[0], parsed[3]);
        java.util.List<Path> files = screenshots == null ? java.util.List.of()
                : screenshots.stream().filter(path -> path != null && Files.isRegularFile(path)).toList();
        if (files.isEmpty()) return;

        Thread worker = new Thread(() -> {
            int sentImages = 0;
            for (Path file : files) {
                try {
                    DiscordWebhook.sendImage(webhook, file);
                    sentImages++;
                } catch (Exception error) {
                    System.err.println("[Nexium] AI evidence image send failed: "
                            + error.getClass().getSimpleName());
                }
            }
            try {
                // Keep the same separate text message used by the existing manual flow.
                DiscordWebhook.sendText(webhook, text);
            } catch (Exception error) {
                System.err.println("[Nexium] AI evidence text send failed: "
                        + error.getClass().getSimpleName());
            }
            if (sentImages == 0) {
                mc.execute(() -> Notifier.show("ИИ: не удалось отправить скриншот в Discord."));
            }
        }, "nexium-ai-discord-evidence");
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
        if (mc.player == null) {
            return ModSettings.getModerNick();
        }

        try {
            ClientPacketListener connection = mc.getConnection();
            if (connection != null) {
                UUID ownId = mc.player.getUUID();
                for (PlayerInfo info : connection.getOnlinePlayers()) {
                    if (ownId.equals(profileId(info.getProfile()))) {
                        String name = info.getProfile().name();
                        if (name != null && !name.isBlank()) {
                            return name;
                        }
                    }
                }
            }
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not read moderator nickname: " + error);
        }

        return mc.player.getName().getString();
    }

    private static String ownRank(String nick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return "";
        }

        try {
            ClientPacketListener connection = mc.getConnection();
            UUID ownId = mc.player.getUUID();

            for (PlayerInfo info : connection.getOnlinePlayers()) {
                if (!ownId.equals(profileId(info.getProfile()))) {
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
            System.err.println("[Nexium] Could not read rank from TAB: " + error);
        }

        try {
            Object team = invokeNoArg(mc.player, "getTeam");
            if (team == null && mc.level != null) {
                Object scoreboard = invokeNoArg(mc.level, "getScoreboard");
                team = invokeOneStringArg(scoreboard, nick, "getPlayersTeam", "getPlayerTeam");
            }

            Object prefix = invokeNoArg(team, "getPlayerPrefix", "getPrefix");
            return cleanRank(componentText(prefix));
        } catch (Throwable error) {
            System.err.println("[Nexium] Could not read scoreboard rank: " + error);
            return "";
        }
    }

    private static String cleanRank(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("[\\s:|]+$", "").trim();
    }

    private static String componentText(Object value) {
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
}
