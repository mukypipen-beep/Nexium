package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Copies a fixed evidence text only after the server sends a punishment confirmation.
 * The offender and reason are read from that server message; moderator and rank
 * are read from the server player list / scoreboard.
 */
public final class Evidence {
    private static final Pattern SERVER_PUNISHMENT = Pattern.compile(
            "(?iu)(?:временно\\s+)?(?:замутил|замутила|забанил|забанила|"
                    + "заблокировал|заблокировала|кикнул|кикнула)\\s+"
                    + "([A-Za-z0-9_]{1,16})\\s+по\\s+причине\\s+(.+)$"
    );

    private static final Pattern TRAILING_DURATION = Pattern.compile(
            "(?iu)\\s+на\\s+\\d+\\s+\\S+(?:\\s+\\S+)*\\s*$"
    );

    private Evidence() {
    }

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

        if (offender.isBlank() || reason.isBlank()) {
            Notifier.show("Не удалось прочитать ник нарушителя или причину");
            return;
        }

        String moderator = ownNick();
        if (moderator.isBlank()) {
            Notifier.show("Не удалось получить ник модератора");
            return;
        }

        String rank = ownRank(moderator);
        if (rank.isBlank()) {
            Notifier.show("Не удалось получить ранг из TAB");
            return;
        }

        String text = moderator + "\\n"
                + rank + "\\n"
                + offender + " + " + reason + "\\n"
                + "прикрепил";

        Thread copier = new Thread(() -> {
            if (ClipboardUtil.copyText(text)) {
                Notifier.show("Текст доказательства скопирован");
            } else {
                Notifier.show("Не удалось скопировать текст");
            }
        }, "nexium-evidence-text");
        copier.setDaemon(true);
        copier.start();
    }

    private static String ownNick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return "";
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
