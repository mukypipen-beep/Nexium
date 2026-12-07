package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class WipeDateScreen extends Screen {
    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm");
    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");
    private static final long DEFAULT_WIPE_TIMESTAMP = 1796391000000L;

    private final Screen parent;
    private EditBox dateField;
    private int px, py, pw, ph;
    private String status = "";

    private int u(int value) { return Math.max(1, (int) Math.round(value * (ph / 220.0))); }

    public WipeDateScreen(Screen parent) {
        super(Component.literal("Nexium - Wipe Date"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(520, Math.max(280, width - 24));
        ph = Math.min(220, Math.max(170, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        clearWidgets();

        dateField = new EditBox(font, px + 18, py + u(88), pw - 36, 20,
                Component.literal("Дата и время вайпа"));
        dateField.setMaxLength(16);
        dateField.setValue(formatTimestamp(ModSettings.getWipeStartTimestamp()));
        addRenderableWidget(dateField);

        int gap = 8;
        int bw = (pw - 36 - gap * 2) / 3;
        int y = py + ph - u(32);
        addRenderableWidget(Button.builder(Component.literal("Сохранить"),
                button -> saveDate()).bounds(px + 18, y, bw, u(20)).build());
        addRenderableWidget(Button.builder(Component.literal("Сбросить"),
                button -> resetDate()).bounds(px + 18 + bw + gap, y, bw, u(20)).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent))
                .bounds(px + 18 + (bw + gap) * 2, y, bw, u(20)).build());
    }

    private static String formatTimestamp(long timestamp) {
        return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(timestamp), MOSCOW)
                .format(FORMAT);
    }

    private void saveDate() {
        try {
            LocalDateTime local = LocalDateTime.parse(dateField.getValue().trim(), FORMAT);
            ModSettings.setWipeStartTimestamp(local.atZone(MOSCOW).toInstant().toEpochMilli());
            status = "Дата вайпа сохранена.";
        } catch (DateTimeParseException error) {
            status = "Неверный формат. Используй ДД.ММ.ГГГГ ЧЧ:ММ";
        }
    }

    private void resetDate() {
        ModSettings.setWipeStartTimestamp(DEFAULT_WIPE_TIMESTAMP);
        dateField.setValue(formatTimestamp(DEFAULT_WIPE_TIMESTAMP));
        status = "Установлена дата по умолчанию: 04.12.2026 16:30 МСК.";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                  float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                   float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        graphics.text(font, "/  Дата вайпа", px + 18 + font.width("NEXIUM") + 6,
                py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());
        graphics.text(font, "Начало вайпа (МСК):", px + 18, py + u(58), UiTheme.text(), shadow);
        graphics.text(font, "Формат: ДД.ММ.ГГГГ ЧЧ:ММ", px + 18, py + u(73),
                UiTheme.muted(), shadow);
        if (!status.isBlank()) {
            graphics.text(font, status, px + 18, py + u(122),
                    status.startsWith("Невер") ? 0xFFFF7777 : UiTheme.accent(), shadow);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
