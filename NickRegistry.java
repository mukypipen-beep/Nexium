package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Nicknames seen in chat plus everything we already remember; used for offline suggestions. */
public final class NickRegistry {
    private static final int MAX_CHAT_NICKS = 20;
    private static final Pattern VALID_NICK = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final String HEADER_DELIMITERS = ":\u00BB>\u2192";
    private static final Map<String, String> CHAT_NICKS = new LinkedHashMap<>();

    private NickRegistry() {
    }

    public static synchronized void recordChatNick(String nick) {
        if (nick == null || !VALID_NICK.matcher(nick).matches()) {
            return;
        }
        String key = nick.toLowerCase(Locale.ROOT);
        CHAT_NICKS.remove(key);
        CHAT_NICKS.put(key, nick);
        while (CHAT_NICKS.size() > MAX_CHAT_NICKS) {
            String oldest = CHAT_NICKS.keySet().iterator().next();
            CHAT_NICKS.remove(oldest);
        }
    }

    /** For servers that send chat as plain game messages: only online players are accepted as authors. */
    public static void recordFromChatText(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        int cut = -1;
        for (int i = 0; i < text.length(); i++) {
            if (HEADER_DELIMITERS.indexOf(text.charAt(i)) >= 0) {
                cut = i;
                break;
            }
        }
        if (cut <= 0 || cut > 80) {
            return;
        }
        Map<String, String> online = onlineNames();
        if (online.isEmpty()) {
            return;
        }
        String found = null;
        for (String token : text.substring(0, cut).split("\\s+")) {
            String clean = token.replaceAll("^[^A-Za-z0-9_]+|[^A-Za-z0-9_]+$", "");
            String actual = online.get(clean.toLowerCase(Locale.ROOT));
            if (actual != null) {
                found = actual;
            }
        }
        if (found != null) {
            recordChatNick(found);
        }
    }

    /** Chat authors first, then punished players, then the old command history. Newest first, no duplicates. */
    public static List<String> allKnown() {
        List<String> ordered = new ArrayList<>();
        synchronized (NickRegistry.class) {
            List<String> chat = new ArrayList<>(CHAT_NICKS.values());
            Collections.reverse(chat);
            ordered.addAll(chat);
        }
        ordered.addAll(PunishLog.recent());
        ordered.addAll(NickHistory.getRecentNames());

        Set<String> seen = new HashSet<>();
        List<String> result = new ArrayList<>();
        for (String nick : ordered) {
            if (seen.add(nick.toLowerCase(Locale.ROOT))) {
                result.add(nick);
            }
        }
        return result;
    }

    private static Map<String, String> onlineNames() {
        Map<String, String> names = new HashMap<>();
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return names;
        }
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            String name = info.getProfile().name();
            if (name != null && !name.isBlank()) {
                names.put(name.toLowerCase(Locale.ROOT), name);
            }
        }
        return names;
    }
}