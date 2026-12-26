package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Extracts player-authored text from the rendered player-chat line. */
public final class AiChatMessageParser {
    public record Parsed(String nickname, UUID uuid, String message) {}
    private AiChatMessageParser() {}

    public static Parsed parse(Component component) {
        if (component == null) return null;
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null) return null;
        String line = component.getString();
        if (line == null || line.isBlank()) return null;

        List<PlayerInfo> players = new ArrayList<>(client.getConnection().getOnlinePlayers());
        players.sort(Comparator.comparingInt(
                (PlayerInfo info) -> info.getProfile().name().length()).reversed());
        String lower = line.toLowerCase(Locale.ROOT);

        for (PlayerInfo info : players) {
            String nickname = info.getProfile().name();
            if (nickname == null || nickname.isBlank()) continue;
            String name = nickname.toLowerCase(Locale.ROOT);
            int from = 0;
            while (from < lower.length()) {
                int at = lower.indexOf(name, from);
                if (at < 0 || at > 120) break;
                int end = at + nickname.length();
                boolean leftBoundary = at == 0 || !isNameChar(lower.charAt(at - 1));
                if (leftBoundary && end < line.length()) {
                    int cursor = end;
                    char next = line.charAt(cursor);
                    if (next == ':' || next == '：' || next == '»' || next == '›'
                            || next == '>' || next == '|' || next == ']' || next == ' ') {
                        while (cursor < line.length()) {
                            char c = line.charAt(cursor);
                            if (c == ':' || c == '：' || c == '»' || c == '›'
                                    || c == '>' || c == '|' || c == ']' || Character.isWhitespace(c)) {
                                cursor++;
                            } else {
                                break;
                            }
                        }
                        String message = line.substring(cursor).trim();
                        if (!message.isBlank()) {
                            UUID uuid = info.getProfile().id();
                            return new Parsed(nickname, uuid, message);
                        }
                    }
                }
                from = at + 1;
            }
        }
        return null;
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
