package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Notifier {
    private static volatile String message = "";
    private static volatile long visibleUntil;
    private static volatile String errorMessage = "";
    private static volatile long errorVisibleUntil;
    private static volatile long lastErrorAt;

    private Notifier() {
    }

    /** Called from any thread after a clipboard operation completes. */
    public static void show(String text) {
        message = text == null ? "" : text;
        visibleUntil = System.currentTimeMillis() + 3_000L;
    }

    /** Displays a failure in the upper-right corner, independently from ordinary notices. */
    public static void showError(String text) {
        String next = text == null ? "Неизвестная ошибка" : text.replaceAll("\\s+", " ").trim();
        if (next.isEmpty()) next = "Неизвестная ошибка";
        long now = System.currentTimeMillis();
        if (next.equals(errorMessage) && now - lastErrorAt < 10_000L) {
            errorVisibleUntil = now + 8_000L;
            return;
        }
        errorMessage = next.length() > 180 ? next.substring(0, 177) + "..." : next;
        errorVisibleUntil = now + 8_000L;
        lastErrorAt = now;
        System.err.println("[Nexium] " + errorMessage);
    }

    /** Draws temporary notices and a separate error banner in the upper-right corner. */
    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        String current = message;
        if (current.isEmpty() || System.currentTimeMillis() > visibleUntil) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (!current.isEmpty() && System.currentTimeMillis() <= visibleUntil) {
            int x = (graphics.guiWidth() - mc.font.width(current)) / 2;
            int y = graphics.guiHeight() - 52;
            graphics.text(mc.font, current, x, y, 0xFFFFFFFF, true);
        }

        String failure = errorMessage;
        if (failure.isEmpty() || System.currentTimeMillis() > errorVisibleUntil) return;
        int maxWidth = Math.min(360, graphics.guiWidth() - 20);
        if (maxWidth < 120) return;
        int textWidth = maxWidth - 20;
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : failure.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (mc.font.width(candidate) <= textWidth) {
                line.setLength(0);
                line.append(candidate);
            } else {
                if (!line.isEmpty()) lines.add(line.toString());
                line.setLength(0);
                line.append(word);
                if (lines.size() >= 2) break;
            }
        }
        if (lines.size() < 3 && !line.isEmpty()) lines.add(line.toString());
        if (lines.isEmpty()) lines.add(failure);
        while (lines.size() > 3) lines.remove(lines.size() - 1);
        int boxWidth = Math.min(maxWidth, lines.stream().mapToInt(mc.font::width).max().orElse(0) + 20);
        int boxHeight = 12 + lines.size() * (mc.font.lineHeight + 2);
        int x = graphics.guiWidth() - boxWidth - 10;
        int y = 10;
        graphics.fill(x, y, x + boxWidth, y + boxHeight, 0xEE641F28);
        graphics.fill(x, y, x + 3, y + boxHeight, 0xFFFF5964);
        graphics.text(mc.font, "NEXIUM: ОШИБКА", x + 10, y + 6, 0xFFFFFFFF, true);
        int lineY = y + 8 + mc.font.lineHeight;
        for (String value : lines) {
            graphics.text(mc.font, value, x + 10, lineY, 0xFFFFE5E7, true);
            lineY += mc.font.lineHeight + 2;
        }
    }
}
