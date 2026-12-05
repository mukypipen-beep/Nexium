package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FlappyAcGrouper {
    private static final long GROUP_TIMEOUT = 120_000L;

    private static final Pattern MESSAGE_PATTERN = Pattern.compile(
            "\\[FlappyAC\\].*?Игрок\\s+([A-Za-z0-9_]{1,16})\\s+провалил проверку",
            Pattern.CASE_INSENSITIVE
    );

    private static final Map<String, Group> GROUPS = new LinkedHashMap<>();

    private static final class Group {
        private final String nickname;
        private int count;
        private long lastMessageTime;

        private Group(String nickname, long time) {
            this.nickname = nickname;
            this.count = 1;
            this.lastMessageTime = time;
        }
    }

    private FlappyAcGrouper() {}

    public static synchronized boolean accept(Component message) {
        if (message == null) {
            return false;
        }

        String text = message.getString();

        if (!text.contains("[FlappyAC]")) {
            return false;
        }

        Matcher matcher = MESSAGE_PATTERN.matcher(text);

        if (!matcher.find()) {
            return false;
        }

        String nickname = matcher.group(1);
        String key = nickname.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();

        Group group = GROUPS.get(key);

        if (group == null || now - group.lastMessageTime >= GROUP_TIMEOUT) {
            GROUPS.put(key, new Group(nickname, now));
        } else {
            group.count++;
            group.lastMessageTime = now;
        }

        return true;
    }

    public static synchronized void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Group>> iterator =
                GROUPS.entrySet().iterator();

        while (iterator.hasNext()) {
            Group group = iterator.next().getValue();

            if (now - group.lastMessageTime < GROUP_TIMEOUT) {
                continue;
            }

            String summary = "[FlappyAC] » Игрок "
                    + group.nickname
                    + " провалил проверку ×"
                    + group.count;

            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                    Component.literal(summary)
            );

            iterator.remove();
        }
    }
}