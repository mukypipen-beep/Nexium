package com.example.nicktab;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Half-scale top-center moderation card. Click handling is routed by a MouseHandler mixin. */
public final class AiModerationHud {
    private static final int OUTER = 4;
    private static final int WIDTH = 155;
    private static final int PAD = 5;
    private static final int BUTTON_HEIGHT = 14;
    private static final float SCALE = 0.5f;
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
            clearHitboxes();
            return;
        }
        AiDetection detection = AiModerationService.activeDetection();
        if (detection == null) {
            clearHitboxes();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        int panelW = Math.min(WIDTH, Math.max(1, (int) (graphics.guiWidth() / SCALE) - 16));
        int screenW = Math.max(1, Math.round(panelW * SCALE));
        int originX = (graphics.guiWidth() - screenW) / 2;
        int originY = OUTER;
        int innerW = panelW - PAD * 2;
        int textW = innerW - 4;
        List<String> messageLines = wrap(mc, detection.latestMessage(), textW, 2);

        int messageH = 4 + messageLines.size() * (mc.font.lineHeight + 1);
        int infoH = detection.hasMuteRules() ? 18 : 9;
        int cy = 19;
        int playerY = cy;
        cy += 10;
        int msgY = cy;
        cy += messageH + 3;
        int infoY = cy;
        cy += infoH + 1;
        int screenshotY = cy;
        cy += 9;
        int buttonsY = cy;
        cy += BUTTON_HEIGHT + 3;
        int queueY = cy;
        int panelH = queueY + 11;

        int buttonGap = 4;
        int buttonW = (innerW - buttonGap) / 2;
        Rect localConfirm = new Rect(PAD, buttonsY, buttonW, BUTTON_HEIGHT);
        Rect localReject = new Rect(PAD + buttonW + buttonGap, buttonsY,
                innerW - buttonW - buttonGap, BUTTON_HEIGHT);

        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(originX, originY);
            pose.scale(SCALE, SCALE);

            UiTheme.drawPanel(graphics, 0, 0, panelW, panelH);
            boolean shadow = !UiTheme.light();
            int left = PAD;
            int right = panelW - PAD;
            int textColor = UiTheme.text();
            int muted = UiTheme.muted();

            graphics.text(mc.font, "NEXIUM", left, 4, UiTheme.accent(), shadow);
            String header = "ИИ · проверка";
            graphics.text(mc.font, header, right - mc.font.width(header), 4, muted, shadow);
            UiTheme.drawDivider(graphics, left, 15, innerW);

            String playerLine = fit(mc, "Игрок: " + detection.nickname(), textW);
            graphics.text(mc.font, playerLine, left, playerY, textColor, shadow);

            UiTheme.drawCard(graphics, left, msgY, innerW, messageH, false);
            int lineY = msgY + 2;
            for (String line : messageLines) {
                graphics.text(mc.font, line, left + 3, lineY, textColor, shadow);
                lineY += mc.font.lineHeight + 1;
            }

            String rules = detection.ruleNumbers().isEmpty()
                    ? "—" : String.join("+", detection.ruleNumbers());
            String confidence = switch (detection.confidence()) {
                case LOW -> "Низкая";
                case MEDIUM -> "Средняя";
                case HIGH -> "Высокая";
            };
            int confidenceColor = switch (detection.confidence()) {
                case LOW -> 0xFFE06B72;
                case MEDIUM -> 0xFFE5B45B;
                case HIGH -> 0xFF55C98A;
            };
            graphics.text(mc.font, fit(mc, "Правила: " + rules, textW), left, infoY, muted, shadow);
            if (detection.hasMuteRules()) {
                String duration = detection.muteDurationsComplete()
                        ? formatDuration(detection.totalMuteMillis()) : "не опр.";
                String detail = "Увер.: " + confidence + " · мут " + duration;
                graphics.text(mc.font, fit(mc, detail, textW), left, infoY + 9, confidenceColor, shadow);
            } else {
                String detail = "Уверенность: " + confidence;
                graphics.text(mc.font, fit(mc, detail, textW), left, infoY, confidenceColor, shadow);
            }

            int screenshotColor = detection.canConfirm() ? 0xFF55C98A : 0xFFE5B45B;
            graphics.text(mc.font, fit(mc, detection.screenshotStatus(), textW),
                    left, screenshotY, screenshotColor, shadow);

            int confirmFill = detection.canConfirm() ? 0xFF277B54 : 0xFF48515D;
            graphics.fill(localConfirm.x(), localConfirm.y(),
                    localConfirm.x() + localConfirm.w(), localConfirm.y() + localConfirm.h(), confirmFill);
            drawCenteredFitted(graphics, mc, "Подтвердить", localConfirm, 0xFFFFFFFF);

            graphics.fill(localReject.x(), localReject.y(),
                    localReject.x() + localReject.w(), localReject.y() + localReject.h(), 0xFF963D46);
            drawCenteredFitted(graphics, mc, "ИИ ошибся", localReject, 0xFFFFFFFF);

            String queue = "В очереди: " + AiModerationService.waitingCount();
            String fittedQueue = fit(mc, queue, textW);
            graphics.text(mc.font, fittedQueue,
                    (panelW - mc.font.width(fittedQueue)) / 2, queueY, muted, shadow);
        } finally {
            pose.popMatrix();
        }

        confirmRect = scaleRect(localConfirm, originX, originY);
        rejectRect = scaleRect(localReject, originX, originY);
        boolean hovered = mouseX >= originX && mouseX < originX + screenW
                && mouseY >= originY && mouseY < originY + Math.round(panelH * SCALE);
        detection.setHovered(hovered);
        renderedId = detection.id();
    }

    private static Rect scaleRect(Rect local, int originX, int originY) {
        int x = originX + Math.round(local.x() * SCALE);
        int y = originY + Math.round(local.y() * SCALE);
        int right = originX + Math.round((local.x() + local.w()) * SCALE);
        int bottom = originY + Math.round((local.y() + local.h()) * SCALE);
        return new Rect(x, y, right - x, bottom - y);
    }

    private static void clearHitboxes() {
        renderedId = "";
        confirmRect = new Rect(0, 0, 0, 0);
        rejectRect = new Rect(0, 0, 0, 0);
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

    private static void drawCenteredFitted(GuiGraphicsExtractor graphics, Minecraft mc,
                                           String value, Rect bounds, int color) {
        String fitted = fit(mc, value, bounds.w() - 4);
        int x = bounds.x() + (bounds.w() - mc.font.width(fitted)) / 2;
        int y = bounds.y() + (bounds.h() - mc.font.lineHeight) / 2;
        graphics.text(mc.font, fitted, x, y, color, true);
    }

    private static String fit(Minecraft mc, String value, int maxWidth) {
        if (value == null || maxWidth <= 0) return "";
        if (mc.font.width(value) <= maxWidth) return value;
        String suffix = "…";
        int end = value.length();
        while (end > 0 && mc.font.width(value.substring(0, end) + suffix) > maxWidth) end--;
        return end == 0 ? "" : value.substring(0, end) + suffix;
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
        if (value == null || value.isBlank()) return List.of("—");
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String remaining = word;
            while (!remaining.isEmpty()) {
                String candidate = line.isEmpty() ? remaining : line + " " + remaining;
                if (mc.font.width(candidate) <= maxWidth) {
                    line.setLength(0);
                    line.append(candidate);
                    remaining = "";
                } else if (!line.isEmpty()) {
                    lines.add(line.toString());
                    line.setLength(0);
                    if (lines.size() >= maxLines) return ellipsizeLast(mc, lines, maxWidth);
                } else {
                    int split = remaining.length();
                    while (split > 1 && mc.font.width(remaining.substring(0, split)) > maxWidth) split--;
                    lines.add(remaining.substring(0, split));
                    remaining = remaining.substring(split);
                    if (lines.size() >= maxLines) return ellipsizeLast(mc, lines, maxWidth);
                }
            }
        }
        if (!line.isEmpty() && lines.size() < maxLines) lines.add(line.toString());
        if (lines.isEmpty()) lines.add("—");
        return List.copyOf(lines);
    }

    private static List<String> ellipsizeLast(Minecraft mc, List<String> source, int maxWidth) {
        List<String> lines = new ArrayList<>(source);
        int lastIndex = lines.size() - 1;
        lines.set(lastIndex, fit(mc, lines.get(lastIndex), Math.max(1, maxWidth - mc.font.width("…"))) + "…");
        return List.copyOf(lines);
    }
}
