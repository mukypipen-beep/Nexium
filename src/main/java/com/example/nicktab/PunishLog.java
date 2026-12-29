package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PunishLog {
    private static final Set<String> PUNISH_COMMANDS = Set.of(
            "ban", "tempban", "ipban", "banip", "unban",
            "mute", "tempmute", "kick", "warn", "tempwarn",
            "jail", "freeze"
    );

    private static final Set<String> TIMED_COMMANDS =
            Set.of("tempban", "tempmute", "tempwarn");

    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("nicktab-journal.txt");

    private static final LinkedList<PlayerStamp> PLAYERS = new LinkedList<>();
    private static final LinkedList<Punishment> EVENTS = new LinkedList<>();
    private static final Pattern SERVER_PUNISHMENT = Pattern.compile(
            "(?iu)\\b([A-Za-z0-9_]{1,16})\\s+(?:был|была|были)\\s+"
                    + "(замучен|забанен|заблокирован|кикнут)\\s+"
                    + "([A-Za-z0-9_]{1,32})\\s*:\\s*(.*)$"
    );
    private static final Pattern HISTORY_STATUS_SUFFIX =
            Pattern.compile("(?iu)\\s*\\[([^\\]]+)\\]\\s*$");
    private static final Pattern HISTORY_AGE = Pattern.compile(
            "(?iu)--\\s*\\[\\s*((?:\\d+\\s*(?:дней|день|дня|часов|час|часа|минут|минута|минуты|секунд|секунда|секунды)\\s*,?\\s*)+)назад\\s*]\\s*--"
    );
    private static final Pattern HISTORY_AGE_PART = Pattern.compile(
            "(?iu)(\\d+)\\s*(дней|день|дня|часов|час|часа|минут|минута|минуты|секунд|секунда|секунды)"
    );
    private static final Pattern HISTORY_REMAINING = Pattern.compile(
            "(?iu)Окончание\\s+через\\s*:\\s*((?:\\d+\\s*(?:дней|день|дня|часов|час|часа|минут|минута|минуты|секунд|секунда|секунды)\\s*,?\\s*)+)"
    );
    private static long pendingHistoryAgeMillis = -1L;
    private static long pendingHistoryAgeReferenceTime = 0L;
    private static long pendingHistoryRemainingMillis = -1L;
    private static long pendingHistoryRemainingExpiresAt = 0L;
    private static long pendingHistoryAgeExpiresAt = 0L;
    private static String pendingHistoryNick = "";
    private static long pendingHistoryExpiresAt = 0L;

    public static final class Punishment {
        public final String nick;
        public final String command;
        public final String duration;
        public final String reason;
        public final String moderator;
        public final long timestamp;
        public final long expiresAt;

        private Punishment(String nick, String command, String duration,
                           String reason, long timestamp, long expiresAt, String moderator) {
            this.nick = nick;
            this.command = command;
            this.duration = duration;
            this.reason = reason;
            this.moderator = moderator == null ? "" : moderator;
            this.timestamp = timestamp;
            this.expiresAt = expiresAt;
        }

        public boolean isBan() {
            return Set.of("ban", "tempban", "ipban", "banip",
                    "server_ban").contains(command);
        }

        public boolean isMute() {
            return Set.of("mute", "tempmute", "server_mute").contains(command);
        }

        public boolean isPermanent() {
            return Set.of("ban", "ipban", "banip", "mute").contains(command);
        }

        public boolean hasExpiry() {
            return expiresAt > 0L;
        }

        public boolean isExpired() {
            return hasExpiry() && System.currentTimeMillis() >= expiresAt;
        }
    }

    private static final class PlayerStamp {
        final String nick;
        final long timestamp;

        PlayerStamp(String nick, long timestamp) {
            this.nick = nick;
            this.timestamp = timestamp;
        }
    }

    static {
        load();
    }

    private PunishLog() {
    }

    private static String ownNick() {
        try {
            Minecraft mc = Minecraft.getInstance();
            return mc == null || mc.getUser() == null ? "" : mc.getUser().getName();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean isOwnNick(String nick) {
        String own = ownNick();
        return nick != null && !own.isBlank() && own.equalsIgnoreCase(nick.trim());
    }

    /** Removes this client's own nickname and its punishments from the local journal. */
    public static synchronized void removeOwnNickFromJournal() {
        String own = ownNick();
        if (own.isBlank()) return;
        boolean changed = PLAYERS.removeIf(player -> player.nick.equalsIgnoreCase(own));
        changed |= EVENTS.removeIf(event -> event.nick.equalsIgnoreCase(own));
        if (changed) save();
    }

    private static List<String> tokenize(String input) {
        List<String> result = new ArrayList<>();
        Matcher matcher = Pattern.compile("\"([^\"]*)\"|'([^']*)'|(\\S+)").matcher(input);
        while (matcher.find()) {
            if (matcher.group(1) != null) result.add(matcher.group(1));
            else if (matcher.group(2) != null) result.add(matcher.group(2));
            else result.add(matcher.group(3));
        }
        return result;
    }

    public static String[] parse(String message) {
        if (message == null) return null;

        String trimmed = message.trim();
        if (!trimmed.startsWith("/")) return null;

        List<String> parts = tokenize(trimmed.substring(1));
        if (parts.size() < 2) return null;

        String command = parts.get(0).toLowerCase(Locale.ROOT);
        int colon = command.lastIndexOf(':');
        if (colon >= 0) command = command.substring(colon + 1);

        if (!PUNISH_COMMANDS.contains(command)) return null;

        String nick = parts.get(1).trim();
        if (nick.isEmpty() || nick.startsWith("@") || nick.startsWith("~")) {
            return null;
        }

        int reasonIndex = TIMED_COMMANDS.contains(command) ? 3 : 2;
        String duration = TIMED_COMMANDS.contains(command) && parts.size() > 2
                ? parts.get(2) : "";

        String reason = parts.size() > reasonIndex
                ? String.join(" ", parts.subList(reasonIndex, parts.size()))
                : "";

        return new String[] {nick, command, duration, reason};
    }

    private static long calculateExpiry(String duration, long timestamp) {
        if (duration == null || duration.isBlank()) return 0L;

        Matcher matcher = Pattern.compile("(?i)^(\\d+)(s|m|h|d|w|mo|y)$")
                .matcher(duration.trim());

        if (!matcher.matches()) return 0L;

        try {
            long amount = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2).toLowerCase(Locale.ROOT);

            long seconds = switch (unit) {
                case "s" -> amount;
                case "m" -> Math.multiplyExact(amount, 60L);
                case "h" -> Math.multiplyExact(amount, 3600L);
                case "d" -> Math.multiplyExact(amount, 86400L);
                case "w" -> Math.multiplyExact(amount, 604800L);
                case "mo" -> Math.multiplyExact(amount, 2592000L);
                case "y" -> Math.multiplyExact(amount, 31536000L);
                default -> 0L;
            };

            return Math.addExact(timestamp, Math.multiplyExact(seconds, 1000L));
        } catch (ArithmeticException error) {
            return 0L;
        }
    }

    /**
     * Starts a fresh snapshot before the player runs /history <nick>.
     * Previous server-derived rows for this player are replaced by the full response.
     */
    /**
     * Starts a server-history import for the requested player. Existing server
     * snapshot rows are replaced; locally recorded commands remain until matched.
     */
    public static synchronized void beginServerHistory(String nick) {
        if (nick == null || !nick.matches("[A-Za-z0-9_]{1,16}") || isOwnNick(nick)) return;
        pendingHistoryNick = nick;
        pendingHistoryExpiresAt = System.currentTimeMillis() + 30_000L;
        pendingHistoryAgeMillis = -1L;
        pendingHistoryAgeReferenceTime = 0L;
        pendingHistoryAgeExpiresAt = 0L;
        pendingHistoryRemainingMillis = -1L;
        pendingHistoryRemainingExpiresAt = 0L;
        EVENTS.removeIf(event -> event.nick.equalsIgnoreCase(nick)
                && (event.command.startsWith("server_") || "server".equals(event.command)));
        save();
    }

    private static long parseTimeParts(String value) {
        if (value == null || value.isBlank()) return -1L;
        long total = 0L;
        Matcher part = HISTORY_AGE_PART.matcher(value);
        boolean found = false;
        while (part.find()) {
            found = true;
            long amount;
            try {
                amount = Long.parseLong(part.group(1));
            } catch (NumberFormatException ignored) {
                continue;
            }
            String unit = part.group(2).toLowerCase(Locale.ROOT);
            long multiplier = switch (unit) {
                case "день", "дня", "дней" -> 86_400_000L;
                case "час", "часа", "часов" -> 3_600_000L;
                case "минута", "минуты", "минут" -> 60_000L;
                case "секунда", "секунды", "секунд" -> 1_000L;
                default -> 0L;
            };
            try {
                total = Math.addExact(total, Math.multiplyExact(amount, multiplier));
            } catch (ArithmeticException ignored) {
                return -1L;
            }
        }
        return found ? total : -1L;
    }

    private static long parseHistoryAgeMillis(String message) {
        Matcher header = HISTORY_AGE.matcher(message);
        return header.find() ? parseTimeParts(header.group(1)) : -1L;
    }

    private static String formatHistoryDuration(long millis) {
        long seconds = Math.max(1L, (millis + 999L) / 1_000L);
        long days = seconds / 86_400L;
        long hours = (seconds % 86_400L) / 3_600L;
        long minutes = (seconds % 3_600L) / 60L;
        long restSeconds = seconds % 60L;
        StringBuilder result = new StringBuilder();
        if (days > 0) result.append(days).append("d");
        if (hours > 0) result.append(hours).append("h");
        if (minutes > 0) result.append(minutes).append("m");
        if (restSeconds > 0 && days == 0 && hours == 0) result.append(restSeconds).append("s");
        return result.toString();
    }

    public static synchronized void recordFromServerMessage(String message) {
        if (message == null || message.isBlank()) return;

        long now = System.currentTimeMillis();
        if (pendingHistoryNick.isBlank() || now > pendingHistoryExpiresAt) {
            pendingHistoryNick = "";
            pendingHistoryAgeMillis = -1L;
            pendingHistoryAgeReferenceTime = 0L;
            pendingHistoryAgeExpiresAt = 0L;
            return;
        }

        if (now > pendingHistoryAgeExpiresAt) {
            pendingHistoryAgeMillis = -1L;
            pendingHistoryAgeReferenceTime = 0L;
        }
        if (now > pendingHistoryRemainingExpiresAt) {
            pendingHistoryRemainingMillis = -1L;
        }

        Matcher remainingMatcher = HISTORY_REMAINING.matcher(message);
        if (remainingMatcher.find()) {
            pendingHistoryRemainingMillis = parseTimeParts(remainingMatcher.group(1));
            pendingHistoryRemainingExpiresAt = now + 15_000L;
        }

        long parsedAge = parseHistoryAgeMillis(message);
        if (parsedAge >= 0L) {
            pendingHistoryAgeMillis = parsedAge;
            // Anchor the relative age to the moment the server's history header arrived,
            // not to the later punishment line that may be delayed in chat delivery.
            pendingHistoryAgeReferenceTime = now;
            pendingHistoryAgeExpiresAt = now + 15_000L;
        }

        Matcher matcher = SERVER_PUNISHMENT.matcher(message);
        boolean changed = false;
        while (matcher.find()) {
            String nick = matcher.group(1);
            if (!nick.equalsIgnoreCase(pendingHistoryNick) || isOwnNick(nick)) continue;

            String verb = matcher.group(2).toLowerCase(Locale.ROOT);
            String serverCommand = switch (verb) {
                case "замучен" -> "server_mute";
                case "забанен", "заблокирован" -> "server_ban";
                case "кикнут" -> "server_kick";
                default -> null;
            };
            if (serverCommand == null) continue;

            // The age header belongs to the next punishment event in the server history.
            // Consume it exactly once, when that event is parsed.
            // Group 3 is the moderator; group 4 is the actual punishment reason.
            String eventDetails = matcher.group(4) == null ? "" : matcher.group(4).trim();
            String historyStatus = null;
            Matcher statusSuffix = HISTORY_STATUS_SUFFIX.matcher(eventDetails);
            if (statusSuffix.find()) {
                historyStatus = statusSuffix.group(1);
                eventDetails = eventDetails.substring(0, statusSuffix.start()).trim();
            }
            String rule = eventDetails;
            long eventTimestamp = pendingHistoryAgeMillis >= 0L
                    ? Math.max(0L, pendingHistoryAgeReferenceTime - pendingHistoryAgeMillis) : now;
            boolean historyExpired = historyStatus != null
                    && (historyStatus.toLowerCase(Locale.ROOT).contains("прош")
                    || historyStatus.toLowerCase(Locale.ROOT).contains("истек")
                    || historyStatus.toLowerCase(Locale.ROOT).contains("expired"));
            long expiresAt = pendingHistoryRemainingMillis >= 0L
                    ? now + pendingHistoryRemainingMillis
                    : historyExpired ? Math.max(1L, eventTimestamp) : 0L;
            String duration = "";
            pendingHistoryAgeMillis = -1L;
            pendingHistoryAgeReferenceTime = 0L;
            pendingHistoryAgeExpiresAt = 0L;
            pendingHistoryRemainingMillis = -1L;
            pendingHistoryRemainingExpiresAt = 0L;

            // The wipe timestamp is the single cutoff for both imported and local records.
            if (eventTimestamp < ModSettings.getWipeStartTimestamp()) continue;

            String localCommand = serverCommand.substring("server_".length());
            Punishment matchingLocal = EVENTS.stream().filter(event -> {
                boolean sameType = switch (localCommand) {
                    case "mute" -> event.isMute();
                    case "ban" -> event.isBan();
                    default -> event.command.equalsIgnoreCase(localCommand);
                };
                return event.nick.equalsIgnoreCase(nick)
                        && sameType
                        && event.reason != null
                        && event.reason.trim().equalsIgnoreCase(rule)
                        && !event.command.startsWith("server_")
                        && Math.abs(event.timestamp - eventTimestamp) <= 120_000L;
            }).findFirst().orElse(null);

            boolean duplicate = EVENTS.stream().anyMatch(event ->
                    event.nick.equalsIgnoreCase(nick)
                            && event.command.equals(serverCommand)
                            && event.reason != null
                            && event.reason.trim().equalsIgnoreCase(rule)
                            && Math.abs(event.timestamp - eventTimestamp) <= 120_000L);
            if (duplicate) continue;

            // Keep the exact duration captured when this client observed the command.
            // For server-only active entries, calculate the original term as elapsed age
            // plus the remaining time, rather than displaying only the remaining time.
            if (matchingLocal != null) {
                if (matchingLocal.duration != null && !matchingLocal.duration.isBlank()) {
                    duration = matchingLocal.duration;
                }
                if (matchingLocal.expiresAt > 0L) {
                    expiresAt = matchingLocal.expiresAt;
                }
                EVENTS.remove(matchingLocal);
            } else if (pendingHistoryRemainingMillis >= 0L && expiresAt > eventTimestamp) {
                duration = formatHistoryDuration(expiresAt - eventTimestamp);
            }

            EVENTS.addFirst(new Punishment(
                    nick, serverCommand, duration, rule, eventTimestamp, expiresAt,
                    matcher.group(3) == null ? "" : matcher.group(3).trim()
            ));
            PLAYERS.removeIf(player -> player.nick.equalsIgnoreCase(nick));
            PLAYERS.addFirst(new PlayerStamp(nick, now));
            changed = true;
        }

        if (changed) save();
    }

    public static synchronized java.util.Map<String, Integer> ruleCountsFor(String nick) {
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>(
                (a, b) -> {
                    String[] aa = a.split("\\.");
                    String[] bb = b.split("\\.");
                    int length = Math.min(aa.length, bb.length);
                    for (int i = 0; i < length; i++) {
                        int compare = Integer.compare(
                                Integer.parseInt(aa[i]), Integer.parseInt(bb[i]));
                        if (compare != 0) return compare;
                    }
                    return Integer.compare(aa.length, bb.length);
                });

        // Local commands and /history are two sources for the same punishment.
        // Count every local record, then add only server records without a matching
        // local record (same player, rule and event time).
        java.util.Map<String, List<Punishment>> localByRule = new LinkedHashMap<>();
        java.util.Map<String, List<Punishment>> serverByRule = new LinkedHashMap<>();

        for (Punishment event : EVENTS) {
            // Unban is a journal event, not a rule violation; never include it
            // in the compact punishment summary shown when hovering a nickname.
            if (!event.nick.equalsIgnoreCase(nick) || event.command.equals("unban")
                    || event.reason == null
                    || event.timestamp < ModSettings.getWipeStartTimestamp()) continue;

            Matcher rule = Pattern.compile("^\\s*(\\d+(?:\\.\\d+)+)\\s*$")
                    .matcher(event.reason);
            if (!rule.matches()) continue;

            String ruleId = rule.group(1);
            java.util.Map<String, List<Punishment>> target =
                    (event.command.startsWith("server_") || "server".equals(event.command))
                            ? serverByRule : localByRule;
            target.computeIfAbsent(ruleId, ignored -> new ArrayList<>()).add(event);
        }

        for (Map.Entry<String, List<Punishment>> entry : localByRule.entrySet()) {
            String ruleId = entry.getKey();
            List<Punishment> localEvents = entry.getValue();
            List<Punishment> serverEvents = serverByRule.getOrDefault(ruleId, List.of());

            int uniqueCount = localEvents.size();
            for (Punishment serverEvent : serverEvents) {
                boolean alreadyInLocalJournal = localEvents.stream().anyMatch(localEvent ->
                        Math.abs(localEvent.timestamp - serverEvent.timestamp) <= 120_000L);
                if (!alreadyInLocalJournal) uniqueCount++;
            }

            counts.put(ruleId, uniqueCount);
        }

        for (Map.Entry<String, List<Punishment>> entry : serverByRule.entrySet()) {
            if (localByRule.containsKey(entry.getKey())) continue;
            counts.put(entry.getKey(), entry.getValue().size());
        }

        return java.util.Collections.unmodifiableMap(counts);
    }

    public static synchronized void recordFromCommand(String message) {
        String[] parsed = parse(message);
        if (parsed == null) return;

        String nick = parsed[0];
        if (isOwnNick(nick)) return;
        String command = parsed[1];
        String duration = parsed[2];
        String reason = parsed[3];
        long now = System.currentTimeMillis();
        if (now < ModSettings.getWipeStartTimestamp()) return;
        long expiry = TIMED_COMMANDS.contains(command)
                ? calculateExpiry(duration, now) : 0L;

        EVENTS.addFirst(new Punishment(
                nick, command, duration, reason, now, expiry, ownNick()
        ));

        PLAYERS.removeIf(player -> player.nick.equalsIgnoreCase(nick));
        PLAYERS.addFirst(new PlayerStamp(nick, now));
        save();
    }

    private static boolean isAfterWipe(Punishment event) {
        return event.timestamp >= ModSettings.getWipeStartTimestamp();
    }

    public static synchronized List<String> recent() {
        removeOwnNickFromJournal();
        List<String> result = new ArrayList<>();
        for (PlayerStamp player : PLAYERS) {
            boolean hasPostWipeEvent = EVENTS.stream().anyMatch(event ->
                    event.nick.equalsIgnoreCase(player.nick) && isAfterWipe(event));
            if (hasPostWipeEvent) result.add(player.nick);
        }
        return result;
    }

    public static synchronized long timestampFor(String nick) {
        long latest = 0L;
        for (Punishment event : EVENTS) {
            if (event.nick.equalsIgnoreCase(nick) && isAfterWipe(event)) {
                latest = Math.max(latest, event.timestamp);
            }
        }
        return latest;
    }

    /** Snapshot of mute records available for explicit AI-history import. */
    public static synchronized List<Punishment> allMutesForTraining() {
        removeOwnNickFromJournal();
        return EVENTS.stream()
                .filter(event -> event.isMute() && isAfterWipe(event))
                .sorted((a, b) -> Long.compare(b.timestamp, a.timestamp))
                .toList();
    }

    public static synchronized List<Punishment> punishmentsFor(String nick) {
        removeOwnNickFromJournal();
        if (isOwnNick(nick)) return List.of();
        List<Punishment> result = new ArrayList<>();
        for (Punishment event : EVENTS) {
            if (event.nick.equalsIgnoreCase(nick) && isAfterWipe(event)) result.add(event);
        }
        result.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
        return result;
    }

    /** Removes one exact punishment from the journal and every view backed by it. */
    public static synchronized boolean removePunishment(Punishment punishment) {
        if (punishment == null || !EVENTS.remove(punishment)) return false;

        String nick = punishment.nick;
        long latest = 0L;
        for (Punishment event : EVENTS) {
            if (event.nick.equalsIgnoreCase(nick) && isAfterWipe(event)) {
                latest = Math.max(latest, event.timestamp);
            }
        }

        PLAYERS.removeIf(player -> player.nick.equalsIgnoreCase(nick));
        if (latest > 0L) PLAYERS.addFirst(new PlayerStamp(nick, latest));
        save();
        return true;
    }

    public static synchronized int countBans(String nick) {
        removeOwnNickFromJournal();
        if (isOwnNick(nick)) return 0;
        int count = 0;
        for (Punishment event : EVENTS) {
            if (event.nick.equalsIgnoreCase(nick) && isAfterWipe(event) && event.isBan()) count++;
        }
        return count;
    }

    public static synchronized int countMutes(String nick) {
        removeOwnNickFromJournal();
        if (isOwnNick(nick)) return 0;
        int count = 0;
        for (Punishment event : EVENTS) {
            if (event.nick.equalsIgnoreCase(nick) && isAfterWipe(event) && event.isMute()) count++;
        }
        return count;
    }

    /** Counts previous mute decisions for one exact rule number (rule 1.10 recidivism). */
    public static synchronized int countMutesForRule(String nick, String ruleNumber) {
        removeOwnNickFromJournal();
        if (nick == null || nick.isBlank() || isOwnNick(nick)
                || ruleNumber == null || !ruleNumber.matches("\\d+(?:\\.\\d+)+")) return 0;
        List<Punishment> matched = new ArrayList<>();
        for (Punishment event : EVENTS) {
            if (!event.nick.equalsIgnoreCase(nick) || !isAfterWipe(event) || !event.isMute()
                    || event.reason == null) continue;
            boolean containsRule = Arrays.asList(event.reason.split("[^0-9.]+")).contains(ruleNumber);
            if (!containsRule) continue;
            boolean eventIsServerMirror = event.command.startsWith("server_") || "server".equals(event.command);
            boolean duplicate = matched.stream().anyMatch(previous -> {
                boolean previousIsServerMirror = previous.command.startsWith("server_")
                        || "server".equals(previous.command);
                return previousIsServerMirror != eventIsServerMirror
                        && previous.reason.equalsIgnoreCase(event.reason)
                        && Math.abs(previous.timestamp - event.timestamp) <= 120_000L;
            });
            if (!duplicate) matched.add(event);
        }
        return matched.size();
    }

    public static synchronized void reloadFromDisk() {
        PLAYERS.clear();
        EVENTS.clear();
        pendingHistoryNick = "";
        pendingHistoryAgeMillis = -1L;
        pendingHistoryRemainingMillis = -1L;
        load();
        ChatPunishmentTooltip.refreshTooltips();
    }

    public static synchronized void clear() {
        PLAYERS.clear();
        EVENTS.clear();
        save();
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        try {
            return new String(Base64.getUrlDecoder().decode(value),
                    StandardCharsets.UTF_8);
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    private static synchronized void load() {
        if (!Files.exists(FILE)) return;

        LinkedHashMap<String, Long> legacy = new LinkedHashMap<>();

        try {
            for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;

                String[] fields = line.split("\\|", -1);

                if ((fields.length == 7 || fields.length == 8) && fields[0].equals("E")) {
                    String nick = decode(fields[1]);
                    String command = decode(fields[2]);
                    String duration = decode(fields[3]);
                    String reason = decode(fields[4]);
                    String moderator = fields.length == 8 ? decode(fields[7]) : "";

                    try {
                        long timestamp = Long.parseLong(fields[5]);
                        long expiry = Long.parseLong(fields[6]);

                        if (!nick.isBlank()) {
                            EVENTS.add(new Punishment(nick, command, duration,
                                    reason, timestamp, expiry, moderator));
                            legacy.merge(nick, timestamp, Math::max);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                } else if (fields.length == 3 && fields[0].equals("P")) {
                    String nick = decode(fields[1]);
                    try {
                        long timestamp = Long.parseLong(fields[2]);
                        if (!nick.isBlank()) legacy.merge(nick, timestamp, Math::max);
                    } catch (NumberFormatException ignored) {
                    }
                } else {
                    // Старый формат: ник|время или просто ник.
                    int separator = line.lastIndexOf('|');
                    String nick = separator >= 0
                            ? line.substring(0, separator) : line;
                    long timestamp = 0L;

                    if (separator >= 0) {
                        try {
                            timestamp = Long.parseLong(line.substring(separator + 1));
                        } catch (NumberFormatException ignored) {
                        }
                    }

                    if (!nick.isBlank()) legacy.merge(nick, timestamp, Math::max);
                }
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not load journal: " + error.getMessage());
        }

        legacy.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .forEach(entry -> PLAYERS.add(
                        new PlayerStamp(entry.getKey(), entry.getValue())
                ));
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            List<String> lines = new ArrayList<>();

            for (PlayerStamp player : PLAYERS) {
                lines.add("P|" + encode(player.nick) + "|" + player.timestamp);
            }

            for (Punishment event : EVENTS) {
                lines.add("E|" + encode(event.nick)
                        + "|" + encode(event.command)
                        + "|" + encode(event.duration)
                        + "|" + encode(event.reason)
                        + "|" + event.timestamp
                        + "|" + event.expiresAt
                        + "|" + encode(event.moderator));
            }

            Files.write(FILE, lines, StandardCharsets.UTF_8);
        } catch (IOException error) {
            System.err.println("[NickTab] Could not save journal: " + error.getMessage());
        }
        // Existing chat messages retain references to these mutable tooltip components.
        ChatPunishmentTooltip.refreshTooltips();
    }
}
