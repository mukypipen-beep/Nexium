package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Wrapped in-game notifications sized to the Nexium panel width. */
public final class Notifier {
    private static final int PANEL_WIDTH = 480;
    private static volatile String message = "";
    private static volatile long visibleUntil;
    private static volatile String errorMessage = "";
    private static volatile long errorVisibleUntil;
    private static volatile long lastErrorAt;
    private static volatile String aiCheckMessage = "";
    private static volatile long aiCheckVisibleUntil;

    private Notifier() {
    }

    public static void show(String text) {
        message = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        visibleUntil = System.currentTimeMillis() + 3_000L;
    }

    public static void showAiCheck(String text) {
        aiCheckMessage = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        aiCheckVisibleUntil = System.currentTimeMillis() + 3_000L;
    }

    public static void showError(String text) {
        String raw = text == null ? "Неизвестная ошибка" : text.trim();
        if (raw.isEmpty()) raw = "Неизвестная ошибка";
        String next = raw.replaceAll("\\s+", " ").trim();

        // Copy the original, unflattened diagnostic text before the display-only limit.
        // Clipboard access is scheduled on Minecraft's client thread.
        String clipboardText = raw;
        try {
            Minecraft.getInstance().execute(() -> {
                if (!ClipboardUtil.copyText(clipboardText)) {
                    System.err.println("[Nexium] Could not copy the full error text to clipboard.");
                }
            });
        } catch (Throwable clipboardError) {
            System.err.println("[Nexium] Could not schedule error clipboard copy: " + clipboardError);
        }

        long now = System.currentTimeMillis();
        if (next.equals(errorMessage) && now - lastErrorAt < 10_000L) {
            errorVisibleUntil = now + 8_000L;
            return;
        }
        errorMessage = next.length() > 500 ? next.substring(0, 497) + "..." : next;
        errorVisibleUntil = now + 8_000L;
        lastErrorAt = now;
        System.err.println("[Nexium] " + errorMessage);
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        int maxWidth = Math.min(PANEL_WIDTH, graphics.guiWidth() - 20);
        if (maxWidth < 140) return;

        String failure = errorMessage;
        if (!failure.isEmpty() && System.currentTimeMillis() <= errorVisibleUntil) {
            drawBanner(graphics, mc, failure, maxWidth, true);
        }

        String checking = aiCheckMessage;
        if (!checking.isEmpty() && System.currentTimeMillis() <= aiCheckVisibleUntil) {
            drawAiCheckBanner(graphics, mc, checking);
        }

        String current = message;
        if (!current.isEmpty() && System.currentTimeMillis() <= visibleUntil) {
            drawBanner(graphics, mc, current, maxWidth, false);
        }
    }

    /** Compact AI-in-progress banner: half size, centered at the top of the screen. */
    private static void drawAiCheckBanner(GuiGraphicsExtractor graphics, Minecraft mc, String value) {
        final float scale = 0.5f;
        final int logicalWidth = Math.min(PANEL_WIDTH, Math.max(140, graphics.guiWidth() * 2 - 24));
        List<String> lines = wrap(mc, value, logicalWidth - 24, 3);
        int logicalHeight = 12 + mc.font.lineHeight + 5
                + lines.size() * (mc.font.lineHeight + 2) + 8;
        int screenWidth = Math.round(logicalWidth * scale);
        int x = (graphics.guiWidth() - screenWidth) / 2;
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, 6);
            pose.scale(scale, scale);
            graphics.fill(0, 0, logicalWidth, logicalHeight, 0xEE202A36);
            graphics.fill(0, 0, 3, logicalHeight, 0xFF59A6D8);
            graphics.text(mc.font, "NEXIUM · ИИ ПРОВЕРЯЕТ", 12, 6, 0xFFFFFFFF, true);
            int lineY = 8 + mc.font.lineHeight + 4;
            for (String line : lines) {
                graphics.text(mc.font, line, 12, lineY, 0xFFFFFFFF, true);
                lineY += mc.font.lineHeight + 2;
            }
        } finally {
            pose.popMatrix();
        }
    }

    private static void drawBanner(GuiGraphicsExtractor graphics, Minecraft mc,
                                   String value, int maxWidth, boolean error) {
        List<String> lines = wrap(mc, value, maxWidth - 24, 4);
        int boxWidth = maxWidth;
        int boxHeight = 12 + mc.font.lineHeight + 5
                + lines.size() * (mc.font.lineHeight + 2) + 8;
        int x = (graphics.guiWidth() - boxWidth) / 2;
        int y = error ? 10 : graphics.guiHeight() - boxHeight - 38;
        int background = error ? 0xEE641F28 : 0xEE202A36;
        int accent = error ? 0xFFFF5964 : 0xFF59A6D8;
        graphics.fill(x, y, x + boxWidth, y + boxHeight, background);
        graphics.fill(x, y, x + 3, y + boxHeight, accent);
        String title = error ? "NEXIUM: ОШИБКА" : "NEXIUM";
        graphics.text(mc.font, title, x + 12, y + 6, 0xFFFFFFFF, true);
        int lineY = y + 8 + mc.font.lineHeight + 4;
        for (String line : lines) {
            graphics.text(mc.font, line, x + 12, lineY,
                    error ? 0xFFFFE5E7 : 0xFFFFFFFF, true);
            lineY += mc.font.lineHeight + 2;
        }
    }

    private static List<String> wrap(Minecraft mc, String value, int maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (value == null || value.isBlank()) return List.of("—");
        StringBuilder line = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (mc.font.width(candidate) <= maxWidth) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }
            if (!line.isEmpty()) lines.add(line.toString());
            line.setLength(0);
            if (mc.font.width(word) <= maxWidth) {
                line.append(word);
            } else {
                StringBuilder fragment = new StringBuilder();
                for (int i = 0; i < word.length(); i++) {
                    String next = fragment.toString() + word.charAt(i);
                    if (mc.font.width(next) > maxWidth && !fragment.isEmpty()) {
                        lines.add(fragment.toString());
                        fragment.setLength(0);
                        if (lines.size() >= maxLines) break;
                    }
                    fragment.append(word.charAt(i));
                }
                if (lines.size() < maxLines && !fragment.isEmpty()) line.append(fragment);
            }
            if (lines.size() >= maxLines) break;
        }
        if (lines.size() < maxLines && !line.isEmpty()) lines.add(line.toString());
        if (lines.isEmpty()) lines.add("—");
        if (lines.size() > maxLines) lines.subList(maxLines, lines.size()).clear();
        if (lines.size() == maxLines) {
            int lastIndex = maxLines - 1;
            String last = lines.get(lastIndex);
            while (!last.isEmpty() && mc.font.width(last + "…") > maxWidth) {
                last = last.substring(0, last.length() - 1);
            }
            lines.set(lastIndex, last + "…");
        }
        return List.copyOf(lines);
    }
}
