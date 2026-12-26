package com.example.nicktab;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Volatile rolling chat context. Ordinary chat is not written to disk. */
public final class AiChatBuffer {
    public record Entry(long id, long timestamp, String playerName, String playerUuid,
                        String pseudonym, String message) {}
    private static final Deque<Entry> ENTRIES = new ArrayDeque<>();
    private static final AtomicLong IDS = new AtomicLong();
    private AiChatBuffer() {}

    public static synchronized Entry add(String playerName, String playerUuid,
                                          String pseudonym, String message) {
        long now = System.currentTimeMillis();
        Entry entry = new Entry(IDS.incrementAndGet(), now, playerName, playerUuid, pseudonym, message);
        ENTRIES.addLast(entry);
        prune(now - 15 * 60_000L);
        while (ENTRIES.size() > 600) ENTRIES.removeFirst();
        return entry;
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

    public static String render(List<Entry> entries, int maxCharacters) {
        if (entries == null || entries.isEmpty()) return "(предыдущих сообщений в буфере нет)";
        int limit = Math.max(1000, maxCharacters);
        StringBuilder text = new StringBuilder();
        for (Entry entry : entries) {
            text.append(entry.pseudonym()).append(": ").append(entry.message()).append('\n');
        }
        if (text.length() <= limit) return text.toString();

        List<Entry> recent = entries.subList(Math.max(0, entries.size() - 20), entries.size());
        int earlierCount = entries.size() - recent.size();
        StringBuilder compact = new StringBuilder();
        compact.append("Сжатая сводка предыдущей переписки: ")
                .append(earlierCount).append(" более ранних сообщений опущены; последние ")
                .append(recent.size()).append(" сообщений приведены дословно.\n");
        for (Entry entry : recent) {
            compact.append(entry.pseudonym()).append(": ").append(entry.message()).append('\n');
        }
        String result = compact.toString();
        return result.length() > limit ? result.substring(result.length() - limit) : result;
    }

    public static synchronized void clear() { ENTRIES.clear(); }

    private static void prune(long cutoff) {
        while (!ENTRIES.isEmpty() && ENTRIES.peekFirst().timestamp() < cutoff) ENTRIES.removeFirst();
    }
}
