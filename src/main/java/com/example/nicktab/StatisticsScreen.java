package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class StatisticsScreen extends Screen {
    private static final String[] STAT_LABELS = {
            "Муты", "Врем. баны", "Пост. баны", "Кики", "Предупр."
    };

    private final Screen parent;

    private int px;
    private int py;
    private int pw;
    private int ph;

    private boolean confirmReset;

    private int u(int value) {
        return Math.max(1, (int) Math.round(value * (ph / 250.0)));
    }

    public StatisticsScreen(Screen parent) {
        super(Component.literal("Nexium - Punishment Statistics"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(520, Math.max(280, width - 24));
        ph = Math.min(250, Math.max(220, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();

        int buttonY = py + ph - u(30);
        int buttonWidth = (pw - 36) / 2;

        if (confirmReset) {
            addRenderableWidget(Button.builder(
                    Component.literal("Подтвердить сброс"),
                    button -> {
                        PunishmentStats.resetAllTime();
                        confirmReset = false;
                        rebuild();
                    }
            ).bounds(px + 12, buttonY, buttonWidth, u(20)).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Отмена"),
                    button -> {
                        confirmReset = false;
                        rebuild();
                    }
            ).bounds(px + 24 + buttonWidth, buttonY, buttonWidth, u(20)).build());
        } else {
            addRenderableWidget(Button.builder(
                    Component.literal("Сбросить общую статистику"),
                    button -> {
                        confirmReset = true;
                        rebuild();
                    }
            ).bounds(px + 12, buttonY, buttonWidth, u(20)).build());

            addRenderableWidget(Button.builder(
                    Component.literal("Назад"),
                    button -> minecraft.gui.setScreen(parent)
            ).bounds(px + 24 + buttonWidth, buttonY, buttonWidth, u(20)).build());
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
        int gap = 12;
        int cardWidth = (pw - 40 - gap) / 2;
        int cardY = py + u(50);
        int cardHeight = u(140);

        drawStatCard(graphics, px + 14, cardY, cardWidth, cardHeight,
                "СЕГОДНЯ",
                s.todayMutes, s.todayTempBans, s.todayPermanentBans,
                s.todayKicks, s.todayWarnings, shadow);

        drawStatCard(graphics, px + 14 + cardWidth + gap, cardY, cardWidth, cardHeight,
                "ЗА ВСЁ ВРЕМЯ",
                s.totalMutes, s.totalTempBans, s.totalPermanentBans,
                s.totalKicks, s.totalWarnings, shadow);

        String footer = confirmReset
                ? "Сбросится только статистика за всё время."
                : "Дневные показатели сбрасываются в полночь.";
        graphics.text(
                font, footer,
                px + (pw - font.width(footer)) / 2,
                py + u(198),
                confirmReset ? 0xFFFF7777 : UiTheme.muted(),
                shadow
        );

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawStatCard(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int cardWidth,
            int cardHeight,
            String title,
            long mutes,
            long tempBans,
            long permanentBans,
            long kicks,
            long warnings,
            boolean shadow
    ) {
        UiTheme.drawCard(graphics, x, y, cardWidth, cardHeight, true);

        long total = mutes + tempBans + permanentBans + kicks + warnings;
        graphics.text(font, title, x + 10, y + u(9), UiTheme.accent(), shadow);
        String totalText = Long.toString(total);
        graphics.text(font, "Всего наказаний", x + 10, y + u(29), UiTheme.muted(), shadow);
        graphics.text(
                font, totalText,
                x + cardWidth - 10 - font.width(totalText),
                y + u(29), UiTheme.text(), shadow
        );
        graphics.fill(x + 8, y + u(47), x + cardWidth - 8, y + u(48), UiTheme.sep());

        drawStatRow(graphics, x, y + u(57), cardWidth, STAT_LABELS[0], mutes, shadow);
        drawStatRow(graphics, x, y + u(73), cardWidth, STAT_LABELS[1], tempBans, shadow);
        drawStatRow(graphics, x, y + u(89), cardWidth, STAT_LABELS[2], permanentBans, shadow);
        drawStatRow(graphics, x, y + u(105), cardWidth, STAT_LABELS[3], kicks, shadow);
        drawStatRow(graphics, x, y + u(121), cardWidth, STAT_LABELS[4], warnings, shadow);
    }

    private void drawStatRow(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int cardWidth,
            String label,
            long value,
            boolean shadow
    ) {
        graphics.text(font, label, x + 10, y, UiTheme.text(), shadow);
        String count = Long.toString(value);
        graphics.text(
                font, count,
                x + cardWidth - 10 - font.width(count),
                y, UiTheme.text(), shadow
        );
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
