package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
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

    private final Screen parent;
    private final String nick;
    private final boolean example;

    private int px;
    private int py;
    private int pw;
    private int ph;
    private long copiedUntil;

    public PlayerDetailsScreen(Screen parent, String nick, boolean example) {
        super(Component.literal("Nexium - Player"));
        this.parent = parent;
        this.nick = nick;
        this.example = example;
    }

    @Override
    protected void init() {
        pw = Math.min(320, Math.max(260, width - 24));
        ph = Math.min(350, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        clearWidgets();

        addRenderableWidget(Button.builder(Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent))
                .bounds(px + 16, py + ph - 30, 90, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Копировать ник"),
                button -> {
                    minecraft.keyboardHandler.setClipboard(nick);
                    copiedUntil = System.currentTimeMillis() + 1500L;
                }).bounds(px + pw - 146, py + ph - 30, 130, 18).build());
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

    private String statusText(PunishLog.Punishment event) {
        if (event.isPermanent()) return "НАВСЕГДА";
        if (event.hasExpiry()) {
            if (event.isExpired()) return "ИСТЁК";
            return "АКТИВЕН · осталось "
                    + formatRemaining(event.expiresAt - System.currentTimeMillis());
        }
        if (event.duration != null && !event.duration.isBlank()) {
            return "СРОК НЕ РАСПОЗНАН: " + event.duration;
        }
        return "СТАТУС НЕИЗВЕСТЕН";
    }

    private String commandName(PunishLog.Punishment event) {
        return switch (event.command) {
            case "ban", "ipban", "banip" -> "Бан";
            case "tempban" -> "Временный бан";
            case "mute" -> "Мут";
            case "tempmute" -> "Временный мут";
            case "kick" -> "Кик";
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
        graphics.text(font, "ИСТЁК", x, y, 0xFFFF5555, shadow);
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

    private void drawRealHistory(GuiGraphicsExtractor graphics,
                                 int x, int y, boolean shadow) {
        List<PunishLog.Punishment> events = PunishLog.punishmentsFor(nick);
        if (events.isEmpty()) {
            graphics.text(font, "No history", x, y, UiTheme.muted(), shadow);
            return;
        }

        List<PunishLog.Punishment> mutes = new ArrayList<>();
        List<PunishLog.Punishment> bans = new ArrayList<>();
        List<PunishLog.Punishment> other = new ArrayList<>();

        for (PunishLog.Punishment event : events) {
            if (event.isMute()) mutes.add(event);
            else if (event.isBan()) bans.add(event);
            else other.add(event);
        }

        graphics.text(font, "ЛОКАЛЬНО ЗАПИСАННЫЕ КОМАНДЫ",
                x, y, 0xFFFFB347, shadow);
        y += 14;
        graphics.text(font, "Это не подтверждённая сервером история.",
                x, y, UiTheme.muted(), shadow);
        y += 12;
        graphics.text(font, "Данные записаны при отправке команды.",
                x, y, UiTheme.muted(), shadow);
        y += 18;

        graphics.text(font, "МУТЫ: " + mutes.size(),
                x, y, UiTheme.text(), shadow);
        y += 14;

        int bottom = py + ph - 58;
        int shown = 0;

        for (PunishLog.Punishment event : mutes) {
            if (y + 38 > bottom) break;
            drawEvent(graphics, event, x, y, shadow);
            y += 40;
            shown++;
        }

        if (!mutes.isEmpty() && shown < mutes.size()) {
            graphics.text(font, "…и ещё " + (mutes.size() - shown),
                    x, y, UiTheme.muted(), shadow);
            y += 14;
        }

        y += 6;
        if (y + 14 <= bottom) {
            graphics.text(font, "БАНЫ: " + bans.size(),
                    x, y, UiTheme.text(), shadow);
            y += 14;
        }

        shown = 0;
        for (PunishLog.Punishment event : bans) {
            if (y + 38 > bottom) break;
            drawEvent(graphics, event, x, y, shadow);
            y += 40;
            shown++;
        }

        if (!bans.isEmpty() && shown < bans.size() && y + 12 <= bottom) {
            graphics.text(font, "…и ещё " + (bans.size() - shown),
                    x, y, UiTheme.muted(), shadow);
            y += 14;
        }

        if (!other.isEmpty() && y + 14 <= bottom) {
            y += 6;
            graphics.text(font, "ДРУГИЕ КОМАНДЫ: " + other.size(),
                    x, y, UiTheme.text(), shadow);
            y += 14;

            for (PunishLog.Punishment event : other) {
                if (y + 38 > bottom) break;
                drawEvent(graphics, event, x, y, shadow);
                y += 40;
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
            graphics.text(font, "Последняя команда: " + formatDate(timestamp),
                    x, y, UiTheme.muted(), shadow);
            y += 20;
            graphics.text(font,
                    "Записано мутов: " + PunishLog.countMutes(nick)
                            + "     Банов: " + PunishLog.countBans(nick),
                    x, y, UiTheme.accent(), shadow);
            y += 20;
            drawRealHistory(graphics, x, y, shadow);
        }

        if (System.currentTimeMillis() < copiedUntil) {
            graphics.text(font, "Ник скопирован",
                    px + (pw - font.width("Ник скопирован")) / 2,
                    py + ph - 52, UiTheme.accent(), shadow);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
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
