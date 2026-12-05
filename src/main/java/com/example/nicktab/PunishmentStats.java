package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PunishmentStats {
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("nicktab-punishment-stats.properties");

    private static final Pattern SUCCESS = Pattern.compile(
            "(?iu)Модератор\\s+([A-Za-z0-9_]{1,16})\\s+" +
            "(временно\\s+замутил|замутил|временно\\s+забанил|забанил|" +
            "кикнул|выгнал|предупредил|выдал\\s+предупреждение)\\s+" +
            "([A-Za-z0-9_]{1,16})\\s+по причине"
    );

    private static LocalDate dailyDate = LocalDate.now();

    private static long todayMutes;
    private static long todayTempBans;
    private static long todayPermanentBans;
    private static long todayKicks;
    private static long todayWarnings;

    private static long totalMutes;
    private static long totalTempBans;
    private static long totalPermanentBans;
    private static long totalKicks;
    private static long totalWarnings;

    static {
        load();
    }

    private PunishmentStats() {
    }

    public static final class Snapshot {
        public final long todayMutes;
        public final long todayTempBans;
        public final long todayPermanentBans;
        public final long todayKicks;
        public final long todayWarnings;

        public final long totalMutes;
        public final long totalTempBans;
        public final long totalPermanentBans;
        public final long totalKicks;
        public final long totalWarnings;

        private Snapshot() {
            todayMutes = PunishmentStats.todayMutes;
            todayTempBans = PunishmentStats.todayTempBans;
            todayPermanentBans = PunishmentStats.todayPermanentBans;
            todayKicks = PunishmentStats.todayKicks;
            todayWarnings = PunishmentStats.todayWarnings;

            totalMutes = PunishmentStats.totalMutes;
            totalTempBans = PunishmentStats.totalTempBans;
            totalPermanentBans = PunishmentStats.totalPermanentBans;
            totalKicks = PunishmentStats.totalKicks;
            totalWarnings = PunishmentStats.totalWarnings;
        }
    }

    public static synchronized void accept(String message, String ownNick) {
        if (message == null || ownNick == null || ownNick.isBlank()) return;

        Matcher matcher = SUCCESS.matcher(message);
        if (!matcher.find()) return;

        String moderator = matcher.group(1);
        if (!moderator.equalsIgnoreCase(ownNick.trim())) return;

        String action = matcher.group(2).toLowerCase(java.util.Locale.ROOT);

        ensureToday();

        if (action.contains("замутил")) {
            todayMutes++;
            totalMutes++;
        } else if (action.contains("забанил") && action.contains("временно")) {
            todayTempBans++;
            totalTempBans++;
        } else if (action.contains("забанил")) {
            todayPermanentBans++;
            totalPermanentBans++;
        } else if (action.contains("кикнул") || action.contains("выгнал")) {
            todayKicks++;
            totalKicks++;
        } else if (action.contains("предупредил") || action.contains("выдал")) {
            todayWarnings++;
            totalWarnings++;
        } else {
            return;
        }

        save();
    }

    public static synchronized Snapshot getSnapshot() {
        ensureToday();
        return new Snapshot();
    }

    public static synchronized void resetAllTime() {
        totalMutes = 0;
        totalTempBans = 0;
        totalPermanentBans = 0;
        totalKicks = 0;
        totalWarnings = 0;
        save();
    }

    private static void ensureToday() {
        LocalDate now = LocalDate.now();

        if (!now.equals(dailyDate)) {
            dailyDate = now;
            todayMutes = 0;
            todayTempBans = 0;
            todayPermanentBans = 0;
            todayKicks = 0;
            todayWarnings = 0;
            save();
        }
    }

    private static long readLong(Properties props, String key) {
        try {
            return Math.max(0L, Long.parseLong(props.getProperty(key, "0")));
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static synchronized void load() {
        if (!Files.exists(FILE)) return;

        try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            Properties props = new Properties();
            props.load(reader);

            totalMutes = readLong(props, "total_mutes");
            totalTempBans = readLong(props, "total_temp_bans");
            totalPermanentBans = readLong(props, "total_permanent_bans");
            totalKicks = readLong(props, "total_kicks");
            totalWarnings = readLong(props, "total_warnings");

            try {
                dailyDate = LocalDate.parse(
                        props.getProperty("daily_date", LocalDate.now().toString())
                );
            } catch (Exception ignored) {
                dailyDate = LocalDate.now();
            }

            todayMutes = readLong(props, "today_mutes");
            todayTempBans = readLong(props, "today_temp_bans");
            todayPermanentBans = readLong(props, "today_permanent_bans");
            todayKicks = readLong(props, "today_kicks");
            todayWarnings = readLong(props, "today_warnings");

            ensureToday();
        } catch (IOException error) {
            System.err.println("[NickTab] Could not load punishment stats: " + error.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());

            Properties props = new Properties();
            props.setProperty("daily_date", dailyDate.toString());

            props.setProperty("today_mutes", Long.toString(todayMutes));
            props.setProperty("today_temp_bans", Long.toString(todayTempBans));
            props.setProperty("today_permanent_bans", Long.toString(todayPermanentBans));
            props.setProperty("today_kicks", Long.toString(todayKicks));
            props.setProperty("today_warnings", Long.toString(todayWarnings));

            props.setProperty("total_mutes", Long.toString(totalMutes));
            props.setProperty("total_temp_bans", Long.toString(totalTempBans));
            props.setProperty("total_permanent_bans", Long.toString(totalPermanentBans));
            props.setProperty("total_kicks", Long.toString(totalKicks));
            props.setProperty("total_warnings", Long.toString(totalWarnings));

            try (var writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                props.store(writer, "Nexium punishment statistics");
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not save punishment stats: " + error.getMessage());
        }
    }
}