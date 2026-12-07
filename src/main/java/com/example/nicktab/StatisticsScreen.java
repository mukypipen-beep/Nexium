package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class StatisticsScreen extends Screen {
    private final Screen parent;

    private int px;
    private int py;
    private int pw;
    private int ph;

    private boolean confirmReset;

    private int u(int value) {
        return Math.max(1, (int) Math.round(value * (ph / 330.0)));
    }

    public StatisticsScreen(Screen parent) {
        super(Component.literal("Nexium - Punishment Statistics"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(520, Math.max(280, width - 24));
        ph = Math.min(330, Math.max(210, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();

        int buttonY = py + ph - 30;
        int buttonWidth = (pw - 36) / 2;

        if (confirmReset) {
            addRenderableWidget(Button.builder(
                    Component.literal("Подтвердить сброс"),
                    button -> {
                        PunishmentStats.resetAllTime();
                        confirmReset = false;
                        rebuild();
                    }
            ).bounds(px + 12, buttonY, buttonWidth, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Отмена"),
                    button -> {
                        confirmReset = false;
                        rebuild();
                    }
            ).bounds(px + 24 + buttonWidth, buttonY, buttonWidth, 20).build());
        } else {
            addRenderableWidget(Button.builder(
                    Component.literal("Сбросить общую статистику"),
                    button -> {
                        confirmReset = true;
                        rebuild();
                    }
            ).bounds(px + 12, buttonY, buttonWidth, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Назад"),
                    button -> minecraft.gui.setScreen(parent)
            ).bounds(px + 24 + buttonWidth, buttonY, buttonWidth, 20).build());
        }
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();

        graphics.text(font, "NEXIUM", px + 18, py + u(17), UiTheme.accent(), shadow);
        graphics.text(
                font, "/  Статистика наказаний",
                px + 18 + font.width("NEXIUM") + 6,
                py + u(17), UiTheme.muted(), shadow
        );

        graphics.fill(px + 12, py + u(40), px + pw - 12, py + u(41), UiTheme.sep());

        PunishmentStats.Snapshot s = PunishmentStats.getSnapshot();

        graphics.text(font, "СЕГОДНЯ", px + 20, py + u(50), UiTheme.accent(), shadow);
        graphics.text(font, "Муты: " + s.todayMutes, px + 24, py + u(70), UiTheme.text(), shadow);
        graphics.text(font, "Временные баны: " + s.todayTempBans, px + 24, py + u(87), UiTheme.text(), shadow);
        graphics.text(font, "Постоянные баны: " + s.todayPermanentBans, px + 24, py + u(104), UiTheme.text(), shadow);
        graphics.text(font, "Кики: " + s.todayKicks, px + 24, py + u(121), UiTheme.text(), shadow);
        graphics.text(font, "Предупреждения: " + s.todayWarnings, px + 24, py + u(138), UiTheme.text(), shadow);

        graphics.text(font, "ЗА ВСЁ ВРЕМЯ", px + 20, py + u(160), UiTheme.accent(), shadow);
        graphics.text(font, "Муты: " + s.totalMutes, px + 24, py + u(181), UiTheme.text(), shadow);
        graphics.text(font, "Временные баны: " + s.totalTempBans, px + 24, py + u(198), UiTheme.text(), shadow);
        graphics.text(font, "Постоянные баны: " + s.totalPermanentBans, px + 24, py + u(215), UiTheme.text(), shadow);
        graphics.text(font, "Кики: " + s.totalKicks, px + 24, py + u(232), UiTheme.text(), shadow);
        graphics.text(font, "Предупреждения: " + s.totalWarnings, px + 24, py + u(249), UiTheme.text(), shadow);

        if (confirmReset) {
            graphics.text(
                    font,
                    "Сбросится только статистика за всё время.",
                    px + 20, py + ph - u(62), 0xFFFF7777, shadow
            );
        } else {
            graphics.text(
                    font,
                    "Дневные показатели сбрасываются в полночь.",
                    px + 20, py + ph - u(62), UiTheme.muted(), shadow
            );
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