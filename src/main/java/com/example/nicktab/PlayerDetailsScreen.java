package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PlayerDetailsScreen extends Screen {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final Pattern RULE_PATTERN =
            Pattern.compile("\\b\\d+(?:\\.\\d+)+\\b");

    private static final int HISTORY_ROW_HEIGHT = 44;
    private static final int DELETE_HIT_PADDING_X = 3;

    private final Screen parent;
    private final String nick;
    private final boolean example;

    private int px;
    private int py;
    private int pw;
    private int ph;
    private long copiedUntil;
    private int historyScroll;
    private int historyTop;
    private int historyBottom;

    public PlayerDetailsScreen(Screen parent, String nick, boolean example) {
        super(Component.literal("Nexium - Player"));
        this.parent = parent;
        this.nick = nick;
        this.example = example;
    }

    @Override
    protected void init() {
        pw = Math.min(320, Math.max(1, width - 24));
        ph = Math.min(350, Math.max(200, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        clearWidgets();

        int buttonGap = 12;
        int buttonWidth = (pw - 40 - buttonGap) / 2;
        int buttonX = px + (pw - (buttonWidth * 2 + buttonGap)) / 2;
        int buttonY = py + ph - 30;
        addRenderableWidget(Button.builder(Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent))
                .bounds(buttonX, buttonY, buttonWidth, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Копировать ник"),
                button -> {
                    minecraft.keyboardHandler.setClipboard(nick);
                    copiedUntil = System.currentTimeMillis() + 1500L;
                }).bounds(buttonX + buttonWidth + buttonGap, buttonY, buttonWidth, 18).build());

    }

    private String formatDate(long timestamp) {
        if (timestamp <= 0L) return "Неизвестно";
        return DATE_FORMAT.format(
                Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
        );
    }

    private String formatRemaining(long millis) {
        if (millis <= 0L) return "истёк";

        long minutes = millis / 60000L;
        long days = minutes / 1440L;
        long hours = (minutes % 1440L) / 60L;
        long restMinutes = minutes % 60L;

        if (days > 0) return days + " д. " + hours + " ч.";
        if (hours > 0) return hours + " ч. " + restMinutes + " мин.";
        return Math.max(1, restMinutes) + " мин.";
    }

    private int statusColor(PunishLog.Punishment event) {
        if (event.isPermanent()) return 0xFFB58AFF;
        if (event.hasExpiry()) {
            return event.isExpired() ? 0xFFFF5555 : 0xFF55D98A;
        }
        return 0xFFFFB347;
    }

    private String formatAppliedDuration(String value) {
        if (value == null || value.isBlank()) return "";
        Matcher matcher = Pattern.compile("(?i)(\\d+)\\s*(mo|[smhdwy])").matcher(value.trim());
        List<String> parts = new ArrayList<>();
        while (matcher.find()) {
            long amount;
            try {
                amount = Long.parseLong(matcher.group(1));
            } catch (NumberFormatException ignored) {
                continue;
            }
            String unit = matcher.group(2).toLowerCase(java.util.Locale.ROOT);
            String label = switch (unit) {
                case "s" -> "с";
                case "m" -> "мин";
                case "h" -> "ч";
                case "d" -> "д";
                case "w" -> "нед.";
                case "mo" -> "мес.";
                case "y" -> "г.";
                default -> "";
            };
            if (!label.isEmpty()) parts.add(amount + " " + label);
        }
        return String.join(" ", parts);
    }

    private String statusText(PunishLog.Punishment event) {
        if ("unban".equals(event.command)) return "БАН СНЯТ";
        String type = event.isMute() ? "МУТ" : event.isBan() ? "БАН" : "НАКАЗАНИЕ";
        if (event.isPermanent()) return type + " БЕССРОЧНЫЙ";
        if (event.hasExpiry()) {
            if (event.isExpired()) {
                String status = type + " ИСТЁК";
                if (event.isMute()) {
                    String duration = formatAppliedDuration(event.duration);
                    if (!duration.isBlank()) status += " (" + duration + ")";
                }
                return status;
            }
            return type + " ДЕЙСТВУЕТ · осталось "
                    + formatRemaining(event.expiresAt - System.currentTimeMillis());
        }
        if (event.duration != null && !event.duration.isBlank()) {
            return "СРОК НЕ РАСПОЗНАН: " + event.duration;
        }
        return "СТАТУС НЕИЗВЕСТЕН";
    }

    private String commandName(PunishLog.Punishment event) {
        return switch (event.command) {
            case "unban" -> "Разбан";
            case "ban", "ipban", "banip", "server_ban" -> "Бан";
            case "tempban" -> "Временный бан";
            case "mute", "server_mute" -> "Мут";
            case "tempmute" -> "Временный мут";
            case "kick", "server_kick" -> "Кик";
            case "warn", "tempwarn" -> "Предупреждение";
            case "jail" -> "Тюрьма";
            case "freeze" -> "Заморозка";
            default -> event.command;
        };
    }

    private void drawReason(GuiGraphicsExtractor graphics, String reason,
                            int x, int y, boolean shadow) {
        String text = reason == null || reason.isBlank()
                ? "Не указана" : reason;

        Matcher matcher = RULE_PATTERN.matcher(text);
        if (!matcher.find()) {
            graphics.text(font, "Причина: " + text, x, y, UiTheme.muted(), shadow);
            return;
        }

        String prefix = "Причина: " + text.substring(0, matcher.start());
        String rule = matcher.group();
        String suffix = text.substring(matcher.end());

        graphics.text(font, prefix, x, y, UiTheme.muted(), shadow);
        int ruleX = x + font.width(prefix);
        graphics.text(font, rule, ruleX, y,
                RulesScreen.colorForRuleNumber(rule), shadow);
        graphics.text(font, suffix, ruleX + font.width(rule), y,
                UiTheme.muted(), shadow);
    }

    private void drawPermanentGradient(GuiGraphicsExtractor graphics,
                                       String text, int x, int y, boolean shadow) {
        int start = 0xFFCFB0FF;
        int end = 0xFF8050C8;
        int length = Math.max(1, text.length());

        for (int i = 0; i < text.length(); i++) {
            float t = (float) i / Math.max(1, length - 1);
            int color = blend(start, end, t);
            String character = text.substring(i, i + 1);
            graphics.text(font, character, x, y, color, shadow);
            x += font.width(character);
        }
    }

    private int blend(int a, int b, float t) {
        int aa = (a >>> 24) & 255;
        int ar = (a >>> 16) & 255;
        int ag = (a >>> 8) & 255;
        int ab = a & 255;

        int ba = (b >>> 24) & 255;
        int br = (b >>> 16) & 255;
        int bg = (b >>> 8) & 255;
        int bb = b & 255;

        int alpha = (int) (aa + (ba - aa) * t);
        int red = (int) (ar + (br - ar) * t);
        int green = (int) (ag + (bg - ag) * t);
        int blue = (int) (ab + (bb - ab) * t);

        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private void drawEvent(GuiGraphicsExtractor graphics,
                           PunishLog.Punishment event,
                           int x, int y, boolean shadow) {
        String title = commandName(event) + " · " + formatDate(event.timestamp);
        graphics.text(font, title, x, y, UiTheme.text(), shadow);
        y += 12;
        String status = statusText(event);
        if (event.isPermanent()) {
            drawPermanentGradient(graphics, status, x, y, shadow);
        } else {
            graphics.text(font, status, x, y, statusColor(event), shadow);
        }
        y += 12;

        drawReason(graphics, event.reason, x, y, shadow);
    }

    private void drawExample(GuiGraphicsExtractor graphics,
                             int x, int y, boolean shadow) {
        graphics.text(font, "ДЕМОНСТРАЦИЯ — НЕ РЕАЛЬНАЯ ИСТОРИЯ",
                x, y, 0xFFFFB347, shadow);
        y += 18;

        graphics.text(font, "Мутов: 2     Банов: 1",
                x, y, UiTheme.accent(), shadow);
        y += 18;

        graphics.text(font, "МУТЫ", x, y, UiTheme.text(), shadow);
        y += 14;
        graphics.text(font, "Мут · 02.12.2026 18:30", x, y, UiTheme.text(), shadow);
        y += 12;
        graphics.text(font, "ИСТЁК · срок 2 ч.", x, y, 0xFFFF5555, shadow);
        y += 12;
        graphics.text(font, "Причина: 2.1 · оскорбления", x, y, UiTheme.muted(), shadow);
        y += 18;

        graphics.text(font, "БАНЫ", x, y, UiTheme.text(), shadow);
        y += 14;
        graphics.text(font, "Временный бан · 03.12.2026 10:00",
                x, y, UiTheme.text(), shadow);
        y += 12;
        graphics.text(font, "АКТИВЕН · осталось 3 д. 4 ч.",
                x, y, 0xFF55D98A, shadow);
        y += 12;
        graphics.text(font, "Причина: нарушение правил сервера",
                x, y, UiTheme.muted(), shadow);
        y += 18;

        graphics.text(font, "Мут · 01.12.2026 12:00",
                x, y, UiTheme.text(), shadow);
        y += 12;
        drawPermanentGradient(graphics, "НАВСЕГДА", x, y, shadow);
        y += 12;
        graphics.text(font, "Причина: повторное нарушение",
                x, y, UiTheme.muted(), shadow);
    }

    private int deleteGlyphX() {
        // Keep the delete cross to the right of the scrollbar, with a small inset
        // from the panel edge so it does not sit against the border.
        return px + pw - 18 - font.width("×");
    }

    private int deleteHitLeft() {
        return deleteGlyphX() - DELETE_HIT_PADDING_X;
    }

    private int deleteHitRight() {
        return deleteGlyphX() + font.width("×") + DELETE_HIT_PADDING_X;
    }

    private void drawRealHistory(GuiGraphicsExtractor graphics,
                                 int x, int y, int mouseX, int mouseY, boolean shadow) {
        List<PunishLog.Punishment> events = PunishLog.punishmentsFor(nick);
        if (events.isEmpty()) {
            historyScroll = 0;
            graphics.text(font, "No history", x, y, UiTheme.muted(), shadow);
            return;
        }

        String historyTitle = "ИСТОРИЯ НАКАЗАНИЙ: " + events.size();
        graphics.text(font, historyTitle, x, y, UiTheme.text(), shadow);
        y += 14;

        historyTop = y;
        historyBottom = py + ph - 54;
        int viewportHeight = Math.max(0, historyBottom - historyTop);
        int contentHeight = events.size() * HISTORY_ROW_HEIGHT;
        int maxScroll = Math.max(0, contentHeight - viewportHeight);
        historyScroll = Math.max(0, Math.min(historyScroll, maxScroll));

        graphics.enableScissor(px + 16, historyTop, px + pw - 20, historyBottom);
        for (int i = 0; i < events.size(); i++) {
            int eventY = historyTop + i * HISTORY_ROW_HEIGHT - historyScroll;
            if (eventY + 40 > historyTop && eventY < historyBottom) {
                drawEvent(graphics, events.get(i), x, eventY, shadow);
            }
        }
        graphics.disableScissor();

        if (maxScroll > 0 && viewportHeight > 0) {
            int trackX = px + pw - 32;
            int trackHeight = viewportHeight;
            int thumbHeight = Math.max(18,
                    trackHeight * viewportHeight / Math.max(viewportHeight, contentHeight));
            int thumbTravel = trackHeight - thumbHeight;
            int thumbY = historyTop + (maxScroll == 0 ? 0
                    : thumbTravel * historyScroll / maxScroll);
            graphics.fill(trackX, historyTop, trackX + 3, historyBottom, UiTheme.sep());
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, UiTheme.accent());
        }

        // Draw delete glyphs after the clipped history and scrollbar so the right edge stays visible.
        int glyphX = deleteGlyphX();
        for (int i = 0; i < events.size(); i++) {
            int eventY = historyTop + i * HISTORY_ROW_HEIGHT - historyScroll;
            if (eventY + 16 > historyTop && eventY < historyBottom) {
                boolean deleteHovered = mouseX >= deleteHitLeft() && mouseX < deleteHitRight()
                        && mouseY >= eventY && mouseY < eventY + 16;
                graphics.text(font, "×", glyphX, eventY + 1,
                        deleteHovered ? 0xFFFFFFFF : 0xFFFF7777, shadow);
            }
        }

    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics,
                                   int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics,
                                   int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();

        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        graphics.text(font, "/  Карточка игрока",
                px + 18 + font.width("NEXIUM") + 6,
                py + 17, UiTheme.muted(), shadow);

        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        UiTheme.drawCard(graphics, px + 12, py + 48, pw - 24, ph - 92, false);
        int x = px + 20;
        int y = py + 58;

        graphics.text(font, "ИГРОК", x, y, UiTheme.muted(), shadow);
        y += 12;
        graphics.text(font, nick, x, y, UiTheme.text(), shadow);
        y += 20;

        if (example) {
            graphics.text(font, "Последняя команда: 03.12.2026 19:54",
                    x, y, UiTheme.muted(), shadow);
            y += 20;
            drawExample(graphics, x, y, shadow);
        } else if (PunishLog.punishmentsFor(nick).isEmpty()) {
            graphics.text(font, "No history", x, y, UiTheme.muted(), shadow);
        } else {
            long timestamp = PunishLog.timestampFor(nick);
            graphics.text(font, "Последнее наказание: " + formatDate(timestamp),
                    x, y, UiTheme.muted(), shadow);
            y += 20;
            graphics.text(font,
                    "Записано мутов: " + PunishLog.countMutes(nick)
                            + "     Банов: " + PunishLog.countBans(nick),
                    x, y, UiTheme.accent(), shadow);
            y += 20;
            drawRealHistory(graphics, x, y, mouseX, mouseY, shadow);
        }

        if (System.currentTimeMillis() < copiedUntil) {
            graphics.text(font, "Ник скопирован",
                    px + (pw - font.width("Ник скопирован")) / 2,
                    py + ph - 52, UiTheme.accent(), shadow);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!example && event.button() == 0
                && event.x() >= deleteHitLeft() && event.x() < deleteHitRight()
                && event.y() >= historyTop && event.y() < historyBottom) {
            List<PunishLog.Punishment> events = PunishLog.punishmentsFor(nick);
            int index = (int) ((event.y() - historyTop + historyScroll) / HISTORY_ROW_HEIGHT);
            int eventY = historyTop + index * HISTORY_ROW_HEIGHT - historyScroll;
            if (index >= 0 && index < events.size()
                    && event.y() >= eventY && event.y() < eventY + 16
                    && PunishLog.removePunishment(events.get(index))) {
                int viewportHeight = Math.max(0, historyBottom - historyTop);
                int contentHeight = Math.max(0, events.size() - 1) * HISTORY_ROW_HEIGHT;
                historyScroll = Math.min(historyScroll,
                        Math.max(0, contentHeight - viewportHeight));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double horizontalAmount, double verticalAmount) {
        if (!example && mouseX >= px + 12 && mouseX <= px + pw - 12
                && mouseY >= historyTop && mouseY <= historyBottom) {
            int viewportHeight = Math.max(0, historyBottom - historyTop);
            int contentHeight = PunishLog.punishmentsFor(nick).size() * HISTORY_ROW_HEIGHT;
            int maxScroll = Math.max(0, contentHeight - viewportHeight);
            if (maxScroll > 0) {
                int scrollDelta = (int) Math.round(verticalAmount * 18.0);
                if (scrollDelta == 0) scrollDelta = (int) Math.signum(verticalAmount);
                historyScroll = Math.max(0, Math.min(maxScroll,
                        historyScroll - scrollDelta));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
