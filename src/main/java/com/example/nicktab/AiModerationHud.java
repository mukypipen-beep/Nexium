package com.example.nicktab;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Compact right-top moderation card. Click handling is routed by a MouseHandler mixin. */
public final class AiModerationHud {
    private static final int OUTER = 8;
    private static final int WIDTH = 310;
    private static final int PAD = 10;
    private static final int BUTTON_HEIGHT = 19;
    private static volatile int mouseX;
    private static volatile int mouseY;
    private static volatile Rect confirmRect = new Rect(0, 0, 0, 0);
    private static volatile Rect rejectRect = new Rect(0, 0, 0, 0);
    private static volatile String renderedId = "";

    private record Rect(int x, int y, int w, int h) {
        boolean contains(int px, int py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private AiModerationHud() {}

    public static void updateMousePosition(double x, double y) {
        mouseX = (int) Math.round(x);
        mouseY = (int) Math.round(y);
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (AiScreenshotCapture.isCapturing()) {
            AiDetection current = AiModerationService.activeDetection();
            if (current != null) current.setHovered(false);
            renderedId = "";
            confirmRect = new Rect(0, 0, 0, 0);
            rejectRect = new Rect(0, 0, 0, 0);
            return;
        }
        AiDetection detection = AiModerationService.activeDetection();
        if (detection == null) {
            renderedId = "";
            confirmRect = new Rect(0, 0, 0, 0);
            rejectRect = new Rect(0, 0, 0, 0);
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        int panelW = Math.min(WIDTH, graphics.guiWidth() - 16);
        if (panelW < 240) return;
        int x = graphics.guiWidth() - panelW - OUTER;
        int y = OUTER;
        int innerW = panelW - PAD * 2;
        List<String> messageLines = wrap(mc, detection.latestMessage(), innerW - 12, 3);

        int messageH = 14 + messageLines.size() * (mc.font.lineHeight + 1) + 4;
        int showMute = detection.hasMuteRules() ? 1 : 0;
        int panelH = 22 + 14 + messageH + 6 + 25 + showMute * 14 + 14 + 14 + 4 + BUTTON_HEIGHT * 2 + 5 + 12 + 8;

        UiTheme.drawPanel(graphics, x, y, panelW, panelH);
        boolean shadow = !UiTheme.light();
        int left = x + PAD;
        int right = x + panelW - PAD;
        int textColor = UiTheme.text();
        int muted = UiTheme.muted();

        graphics.text(mc.font, "NEXIUM", left, y + 7, UiTheme.accent(), shadow);
        String header = "Проверка чата";
        graphics.text(mc.font, header, right - mc.font.width(header), y + 7, muted, shadow);
        UiTheme.drawDivider(graphics, left, y + 21, innerW);

        int cy = y + 27;
        String playerLine = "ИГРОК: " + detection.nickname();
        graphics.text(mc.font, playerLine, left, cy, textColor, shadow);
        cy += 15;

        int msgY = cy;
        UiTheme.drawCard(graphics, left, msgY, innerW, messageH, false);
        graphics.text(mc.font, "СООБЩЕНИЕ", left + 6, msgY + 3, muted, shadow);
        int lineY = msgY + 14;
        for (String line : messageLines) {
            graphics.text(mc.font, line, left + 7, lineY, textColor, shadow);
            lineY += mc.font.lineHeight + 1;
        }
        cy = msgY + messageH + 5;

        graphics.text(mc.font, "Правила:", left, cy, muted, shadow);
        String ruleText = detection.ruleNumbers().isEmpty()
                ? "—" : String.join(" + ", detection.ruleNumbers());
        graphics.text(mc.font, ruleText, left + mc.font.width("Правила: "), cy, UiTheme.accent(), shadow);
        cy += 14;

        if (showMute == 1) {
            String duration = detection.muteDurationsComplete()
                    ? formatDuration(detection.totalMuteMillis()) : "Не определено";
            graphics.text(mc.font, "Мут: " + duration, right - mc.font.width("Мут: " + duration), cy, textColor, shadow);
            cy += 14;
        }

        String confidence = switch (detection.confidence()) {
            case LOW -> "Низкая";
            case MEDIUM -> "Средняя";
            case HIGH -> "Высокая";
        };
        graphics.text(mc.font, "Уверенность: " + confidence, left, cy, muted, shadow);
        int confidenceColor = switch (detection.confidence()) {
            case LOW -> 0xFFE06B72;
            case MEDIUM -> 0xFFE5B45B;
            case HIGH -> 0xFF55C98A;
        };
        graphics.text(mc.font, confidence, right - mc.font.width(confidence), cy, confidenceColor, shadow);
        cy += 14;

        String screenshot = detection.screenshotStatus();
        int screenshotColor = detection.canConfirm() ? 0xFF55C98A : 0xFFE5B45B;
        graphics.text(mc.font, screenshot, left, cy, screenshotColor, shadow);
        cy += 14;

        int buttonW = innerW;
        confirmRect = new Rect(left, cy, buttonW, BUTTON_HEIGHT);
        int confirmFill = detection.canConfirm() ? 0xFF277B54 : 0xFF48515D;
        graphics.fill(confirmRect.x(), confirmRect.y(),
                confirmRect.x() + confirmRect.w(), confirmRect.y() + confirmRect.h(), confirmFill);
        drawCentered(graphics, mc, "Подтвердить нарушение", confirmRect, 0xFFFFFFFF);

        cy += BUTTON_HEIGHT + 5;
        rejectRect = new Rect(left, cy, buttonW, BUTTON_HEIGHT);
        graphics.fill(rejectRect.x(), rejectRect.y(),
                rejectRect.x() + rejectRect.w(), rejectRect.y() + rejectRect.h(), 0xFF963D46);
        drawCentered(graphics, mc, "Закрыть / ИИ ошибся", rejectRect, 0xFFFFFFFF);

        cy += BUTTON_HEIGHT + 5;
        String queue = "Ещё обнаружений в очереди: " + AiModerationService.waitingCount();
        graphics.text(mc.font, queue,
                x + (panelW - mc.font.width(queue)) / 2, cy, muted, shadow);

        boolean hovered = mouseX >= x && mouseX < x + panelW && mouseY >= y && mouseY < y + panelH;
        detection.setHovered(hovered);
        renderedId = detection.id();
    }

    public static boolean handleClick(int x, int y) {
        if (x < 0 || y < 0) {
            x = mouseX;
            y = mouseY;
        }
        String id = renderedId;
        if (id.isBlank()) return false;
        AiDetection detection = AiModerationService.activeDetection();
        if (detection == null || !detection.id().equals(id)) return false;

        if (confirmRect.contains(x, y)) {
            if (!detection.canConfirm()) {
                Notifier.show("Нельзя подтвердить: скриншот не создан.");
                return true;
            }
            AiModerationService.confirm(id);
            return true;
        }
        if (rejectRect.contains(x, y)) {
            AiModerationService.reject(id);
            return true;
        }
        return false;
    }

    private static void drawCentered(GuiGraphicsExtractor graphics, Minecraft mc,
                                     String value, Rect bounds, int color) {
        int x = bounds.x() + (bounds.w() - mc.font.width(value)) / 2;
        int y = bounds.y() + (bounds.h() - mc.font.lineHeight) / 2;
        graphics.text(mc.font, value, x, y, color, true);
    }

    private static String formatDuration(long millis) {
        long totalMinutes = Math.max(1L, (millis + 59_999L) / 60_000L);
        long days = totalMinutes / 1440L;
        long hours = (totalMinutes % 1440L) / 60L;
        long minutes = totalMinutes % 60L;
        if (days > 0) return days + "д " + hours + "ч";
        if (hours > 0) return hours + "ч " + minutes + "м";
        return totalMinutes + "м";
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
            } else {
                if (!line.isEmpty()) lines.add(line.toString());
                line.setLength(0);
                line.append(word);
                if (lines.size() >= maxLines) break;
            }
        }
        if (lines.size() < maxLines && !line.isEmpty()) lines.add(line.toString());
        if (lines.isEmpty()) lines.add(value.substring(0, Math.min(value.length(), 32)));
        if (lines.size() == maxLines) {
            String last = lines.get(maxLines - 1);
            if (lines.size() < 1) return lines;
            while (!last.isEmpty() && mc.font.width(last + "…") > maxWidth) {
                last = last.substring(0, last.length() - 1);
            }
            lines.set(maxLines - 1, last + "…");
        }
        return List.copyOf(lines);
    }
}
