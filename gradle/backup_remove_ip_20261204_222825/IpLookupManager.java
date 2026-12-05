package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IpLookupManager {
    public enum Status {
        ONLINE, OFFLINE, BANNED, UNKNOWN
    }

    public record Entry(String nickname, Status status) {}

    private static final Pattern NICK_PATTERN =
            Pattern.compile("[A-Za-z0-9_]{3,16}");

    private static final long RESPONSE_TIMEOUT = 1400L;

    private static final Map<String, Entry> RESULTS = new LinkedHashMap<>();

    private static boolean active;
    private static boolean soundPlayed;
    private static String target = "";
    private static long lastMessageTime;

    private IpLookupManager() {}

    public static synchronized void begin(String nickname) {
        RESULTS.clear();
        target = nickname;
        active = true;
        soundPlayed = false;
        lastMessageTime = System.currentTimeMillis();
    }

    public static synchronized void onMessage(Component message) {
        if (!active || message == null) {
            return;
        }

        String plain = message.getString();

        if (plain.contains("Сканирование")) {
            lastMessageTime = System.currentTimeMillis();
            return;
        }

        message.visit((style, text) -> {
            parseFragment(style, text);
            return Optional.empty();
        }, Style.EMPTY);

        lastMessageTime = System.currentTimeMillis();
    }

    private static synchronized void parseFragment(Style style, String text) {
        Status status = detectStatus(style);
        if (status == Status.UNKNOWN) {
            return;
        }

        Matcher matcher = NICK_PATTERN.matcher(text);

        while (matcher.find()) {
            String nickname = matcher.group();

            if (nickname.equalsIgnoreCase(target)) {
                continue;
            }

            RESULTS.put(nickname.toLowerCase(), new Entry(nickname, status));
        }
    }

    private static Status detectStatus(Style style) {
        if (style == null || style.getColor() == null) {
            return Status.UNKNOWN;
        }

        int color = style.getColor().getValue() & 0xFFFFFF;

        if (style.isUnderlined() && color == 0xAA0000) {
            return Status.BANNED;
        }

        if (color == 0x55FF55 || color == 0x00FF00) {
            return Status.ONLINE;
        }

        if (color == 0xFF5555 || color == 0xFF0000) {
            return Status.OFFLINE;
        }

        return Status.UNKNOWN;
    }

    public static synchronized void tick() {
        if (!active || System.currentTimeMillis() - lastMessageTime < RESPONSE_TIMEOUT) {
            return;
        }

        active = false;

        boolean hasBanned = RESULTS.values().stream()
                .anyMatch(entry -> entry.status() == Status.BANNED);

        if (hasBanned && !soundPlayed) {
            soundPlayed = true;
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F)
            );
        }
    }

    public static synchronized List<Entry> getResults() {
        return new ArrayList<>(RESULTS.values());
    }

    public static synchronized boolean isActive() {
        return active;
    }

    public static synchronized String getTarget() {
        return target;
    }

    public static synchronized void clear() {
        RESULTS.clear();
        active = false;
        target = "";
        soundPlayed = false;
    }
}
