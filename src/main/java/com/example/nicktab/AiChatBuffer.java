package com.example.nicktab;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Volatile rolling chat context. Ordinary chat is not written to disk. */
public final class AiChatBuffer {
    public record Entry(long id, long timestamp, String playerName, String playerUuid,
                        String pseudonym, String message, String rank, boolean teamMember) {}
    private static final Deque<Entry> ENTRIES = new ArrayDeque<>();
    private static final AtomicLong IDS = new AtomicLong();
    private AiChatBuffer() {}

    public static synchronized Entry add(String playerName, String playerUuid,
                                          String pseudonym, String message, String rank, boolean teamMember) {
        long now = System.currentTimeMillis();
        Entry entry = new Entry(IDS.incrementAndGet(), now, playerName, playerUuid, pseudonym, message,
                rank == null ? "" : rank, teamMember);
        ENTRIES.addLast(entry);
        prune(now - 15 * 60_000L);
        while (ENTRIES.size() > 600) ENTRIES.removeFirst();
        return entry;
    }

    public record EvidenceContext(String transcript, long timestamp) {}

    /** Captures a small chronological window around the exact message flagged by AI. */
    public static synchronized EvidenceContext evidenceContext(long messageId, int before, int after) {
        List<Entry> all = new ArrayList<>(ENTRIES);
        int target = -1;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id() == messageId) { target = i; break; }
        }
        if (target < 0) return new EvidenceContext("", 0L);
        int from = Math.max(0, target - Math.max(0, before));
        int to = Math.min(all.size(), target + Math.max(0, after) + 1);
        StringBuilder transcript = new StringBuilder();
        for (int i = from; i < to; i++) {
            Entry entry = all.get(i);
            if (!transcript.isEmpty()) transcript.append("\n");
            transcript.append(i == target ? "[НАРУШЕНИЕ] " : "")
                    .append(String.format(java.util.Locale.ROOT, "[%tT] ", entry.timestamp()))
                    .append(entry.playerName()).append(": ").append(entry.message());
        }
        return new EvidenceContext(transcript.toString(), all.get(target).timestamp());
    }

    /** Returns up to {@code limit} earlier messages from the same player as the target. */
    public static synchronized List<Entry> beforeForPlayer(Entry target, int limit) {
        if (target == null || limit <= 0) return List.of();
        List<Entry> result = new ArrayList<>();
        for (Entry entry : ENTRIES) {
            if (entry.id() >= target.id()) continue;
            boolean samePlayer;
            if (target.playerUuid() != null && !target.playerUuid().isBlank()
                    && entry.playerUuid() != null && !entry.playerUuid().isBlank()) {
                samePlayer = target.playerUuid().equalsIgnoreCase(entry.playerUuid());
            } else {
                samePlayer = target.playerName() != null && entry.playerName() != null
                        && target.playerName().equalsIgnoreCase(entry.playerName());
            }
            if (samePlayer) result.add(entry);
        }
        int from = Math.max(0, result.size() - Math.min(4, limit));
        return List.copyOf(result.subList(from, result.size()));
    }

    public static synchronized List<Entry> before(long messageId, int minutes) {
        long cutoff = System.currentTimeMillis() - Math.max(1, Math.min(15, minutes)) * 60_000L;
        List<Entry> result = new ArrayList<>();
        for (Entry entry : ENTRIES) {
            if (entry.id() != messageId && entry.timestamp() >= cutoff && entry.id() < messageId) {
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    /** Returns recent chat messages authored by one exact player nickname. */
    public static synchronized List<Entry> forPlayer(String playerName, int minutes, int limit) {
        if (playerName == null || playerName.isBlank() || limit <= 0) return List.of();
        long cutoff = System.currentTimeMillis() - Math.max(1, Math.min(15, minutes)) * 60_000L;
        List<Entry> result = new ArrayList<>();
        for (Entry entry : ENTRIES) {
            if (entry.timestamp() >= cutoff && entry.playerName() != null
                    && entry.playerName().equalsIgnoreCase(playerName)) {
                result.add(entry);
            }
        }
        if (result.size() > limit) {
            return List.copyOf(result.subList(result.size() - limit, result.size()));
        }
        return List.copyOf(result);
    }

    public static String render(List<Entry> entries, int maxCharacters) {
        if (entries == null || entries.isEmpty()) return "(предыдущих сообщений в буфере нет)";
        int limit = Math.max(1000, maxCharacters);

        StringBuilder full = new StringBuilder();
        for (Entry entry : entries) {
            full.append(entry.teamMember() ? "[КОМАНДА · " + entry.rank() + "] " : "")
                    .append(entry.pseudonym()).append(": ").append(entry.message()).append('\n');
        }
        if (full.length() <= limit) return full.toString();

        // Preserve as many newest messages verbatim as fit; never cut a message in half.
        List<Entry> recent = new ArrayList<>();
        int recentCharacters = 0;
        int firstRecentIndex = entries.size();
        int recentBudget = Math.max(700, limit * 2 / 3);
        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry entry = entries.get(i);
            int lineLength = entry.pseudonym().length() + entry.message().length() + (entry.teamMember() ? 24 : 3);
            if (!recent.isEmpty() && recentCharacters + lineLength > recentBudget) break;
            recent.add(0, entry);
            recentCharacters += lineLength;
            firstRecentIndex = i;
        }

        List<Entry> older = entries.subList(0, firstRecentIndex);
        String summary = buildExtractiveSummary(older, Math.max(0, limit - recentCharacters - 64));
        StringBuilder result = new StringBuilder(summary);
        if (!recent.isEmpty()) {
            if (!result.isEmpty()) result.append("\nПОСЛЕДНИЕ СООБЩЕНИЯ (дословно):\n");
            for (Entry entry : recent) {
                result.append(entry.teamMember() ? "[КОМАНДА · " + entry.rank() + "] " : "")
                        .append(entry.pseudonym()).append(": ").append(entry.message()).append('\n');
            }
        }
        return result.toString();
    }

    private static String buildExtractiveSummary(List<Entry> older, int budget) {
        if (older == null || older.isEmpty() || budget <= 0) return "";
        java.util.Map<String, Integer> participantCounts = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> wordCounts = new java.util.HashMap<>();
        java.util.Set<String> stopWords = java.util.Set.of(
                "что", "это", "как", "для", "или", "если", "уже", "там", "тут",
                "его", "она", "они", "мне", "тебе", "вам", "нас", "вас", "меня",
                "тебя", "себя", "при", "под", "над", "без", "все", "всё", "был",
                "была", "были", "будет", "будут", "есть", "нет", "да", "ну",
                "the", "and", "for", "you", "are", "was", "with", "that", "this");
        for (Entry entry : older) {
            participantCounts.merge(entry.pseudonym(), 1, Integer::sum);
            for (String token : entry.message().toLowerCase(java.util.Locale.ROOT)
                    .split("[^\\p{L}\\p{N}]+")) {
                if (token.length() >= 4 && !stopWords.contains(token)) {
                    wordCounts.merge(token, 1, Integer::sum);
                }
            }
        }

        StringBuilder summary = new StringBuilder("СВОДКА БОЛЕЕ РАННЕЙ ПЕРЕПИСКИ (извлечённые данные):\n");
        summary.append("Сообщений: ").append(older.size()).append(". Участники: ");
        summary.append(participantCounts.entrySet().stream()
                .map(e -> e.getKey() + " — " + e.getValue())
                .collect(java.util.stream.Collectors.joining(", "))).append(".\n");

        String keywords = wordCounts.entrySet().stream()
                .sorted(java.util.Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .collect(java.util.stream.Collectors.joining(", "));
        if (!keywords.isBlank()) summary.append("Повторяющиеся слова/темы: ").append(keywords).append(".\n");

        // Keep a few complete representative quotes (not paraphrases) from older messages.
        List<Entry> quotes = new ArrayList<>(older);
        quotes.sort(java.util.Comparator.comparingInt((Entry e) -> e.message().length()).reversed());
        for (int i = 0; i < Math.min(5, quotes.size()); i++) {
            Entry quote = quotes.get(i);
            String line = quote.pseudonym() + " (дословная цитата): " + quote.message() + "\n";
            if (summary.length() + line.length() > budget) continue;
            summary.append(line);
        }
        if (summary.length() > budget) return summary.substring(0, budget);
        return summary.toString();
    }

    public static synchronized void clear() { ENTRIES.clear(); }

    private static void prune(long cutoff) {
        while (!ENTRIES.isEmpty() && ENTRIES.peekFirst().timestamp() < cutoff) ENTRIES.removeFirst();
    }
}
