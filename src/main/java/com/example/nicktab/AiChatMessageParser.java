package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts author, rank and message from rendered player-chat lines. */
public final class AiChatMessageParser {
    public record Parsed(String nickname, UUID uuid, String message, String rank, boolean teamMember) {}
    private static final Map<Integer,String> SMALL_CAPS = Map.ofEntries(
        Map.entry((int)'ᴛ',"t"),Map.entry((int)'ᴇ',"e"),Map.entry((int)'x',"x"),
        Map.entry((int)'ᴀ',"a"),Map.entry((int)'ᴅ',"d"),Map.entry((int)'ᴍ',"m"),
        Map.entry((int)'ɪ',"i"),Map.entry((int)'ʟ',"l"),Map.entry((int)'ʜ',"h"),
        Map.entry((int)'ᴏ',"o"),Map.entry((int)'ᴡ',"w"),Map.entry((int)'ʀ',"r"),
        Map.entry((int)'ɴ',"n"),Map.entry((int)'ᴘ',"p"),Map.entry((int)'ᴊ',"j"));
    private static final Map<String,String> TEAM_RANKS = Map.ofEntries(
        Map.entry("helper","Helper"),Map.entry("sthelper","St Helper"),
        Map.entry("mlmoder","ml moder"),Map.entry("moder","moder"),
        Map.entry("stmoder","st moder"),Map.entry("glmoder","gl moder"),
        Map.entry("admin","admin"),Map.entry("texadmin","tex admin"),
        Map.entry("owner","owner"));
    private AiChatMessageParser() {}

    public static Parsed parse(Component component) {
        if (component == null) return null;
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null) return null;
        String line = component.getString();
        if (line == null || line.isBlank()) return null;
        List<PlayerInfo> players = new ArrayList<>(client.getConnection().getOnlinePlayers());
        players.sort(Comparator.comparingInt((PlayerInfo info) -> info.getProfile().name().length()).reversed());
        String lower = line.toLowerCase(Locale.ROOT);
        for (PlayerInfo info : players) {
            String nickname = info.getProfile().name();
            if (nickname == null || nickname.isBlank()) continue;
            String name = nickname.toLowerCase(Locale.ROOT);
            int from = 0;
            while (from < lower.length()) {
                int at = lower.indexOf(name, from);
                if (at < 0 || at > 180) break;
                int end = at + nickname.length();
                boolean leftBoundary = at == 0 || !isNameChar(lower.charAt(at - 1));
                if (leftBoundary && end < line.length()) {
                    char next = line.charAt(end);
                    if (next == ':' || next == '：' || next == '»' || next == '›'
                            || next == '>' || next == '|' || next == ']' || next == ' ' || next == '-') {
                        String prefix = line.substring(0, at);
                        String rank = detectTeamRank(prefix);
                        String cached = TeamRosterStore.getRank(nickname);
                        if (rank != null) TeamRosterStore.remember(nickname, rank);
                        else if (hasRankDelimiter(prefix)) TeamRosterStore.forget(nickname);
                        String effectiveRank = rank != null ? rank : TeamRosterStore.getRank(nickname);
                        int cursor = end;
                        while (cursor < line.length() && (Character.isWhitespace(line.charAt(cursor))
                                || line.charAt(cursor) == ':' || line.charAt(cursor) == '：'
                                || line.charAt(cursor) == '»' || line.charAt(cursor) == '›'
                                || line.charAt(cursor) == '>' || line.charAt(cursor) == '|'
                                || line.charAt(cursor) == ']' || line.charAt(cursor) == '-')) cursor++;
                        String message = line.substring(cursor).trim();
                        if (!message.isBlank()) return new Parsed(nickname, info.getProfile().id(),
                                message, effectiveRank == null ? "" : effectiveRank, effectiveRank != null);
                    }
                }
                from = at + 1;
            }
        }
        return null;
    }

    private static String detectTeamRank(String prefix) {
        String normalized = normalize(prefix);
        for (Map.Entry<String,String> rank : TEAM_RANKS.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String,String> entry) -> entry.getKey().length()).reversed())
                .toList()) {
            if (normalized.contains(rank.getKey())) return rank.getValue();
        }
        return null;
    }

    private static boolean hasRankDelimiter(String prefix) {
        return prefix.indexOf('»') >= 0 || prefix.indexOf('›') >= 0 || prefix.indexOf(']') >= 0;
    }

    private static String normalize(String value) {
        StringBuilder expanded = new StringBuilder();
        value.codePoints().forEach(cp -> expanded.append(SMALL_CAPS.getOrDefault(cp, new String(Character.toChars(cp)))));
        String decomposed = Normalizer.normalize(expanded, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT);
        return decomposed.replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
