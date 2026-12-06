package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HomeScreen extends Screen {
    private final Screen parent;
    private int px, py, pw, ph;

    public HomeScreen(Screen parent) {
        super(Component.literal("Nexium - Home"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(390, Math.max(320, width - 40));
        ph = Math.min(282, Math.max(250, height - 40));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int gap = 8;
        int bw = (pw - 36 - gap) / 2;
        int left = px + 18;
        int right = left + bw + gap;
        int row1 = py + 104;
        int row2 = row1 + 38;
        addRenderableWidget(Button.builder(Component.literal("Правила сервера"),
                b -> NexiumTabs.open(this, NexiumTabs.RULES)).bounds(left, row1, bw, 28).build());
        addRenderableWidget(Button.builder(Component.literal("Журнал наказаний"),
                b -> NexiumTabs.open(this, NexiumTabs.JOURNAL)).bounds(right, row1, bw, 28).build());
        addRenderableWidget(Button.builder(Component.literal("Скриншоты"),
                b -> NexiumTabs.open(this, NexiumTabs.SCREENSHOTS)).bounds(left, row2, bw, 28).build());
        addRenderableWidget(Button.builder(Component.literal("Настройки"),
                b -> NexiumTabs.open(this, NexiumTabs.SETTINGS)).bounds(right, row2, bw, 28).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", px + 18, py + 18, UiTheme.accent(), shadow);
        graphics.text(font, "/ Главная", px + 18 + font.width("NEXIUM") + 7, py + 18, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 43, UiTheme.sep());
        graphics.text(font, "ПАНЕЛЬ УПРАВЛЕНИЯ", px + 18, py + 53, UiTheme.accent(), shadow);
        graphics.text(font, "Инструменты и данные Nexium в одном месте", px + 18, py + 70, UiTheme.muted(), shadow);
        int cardTop = py + 194;
        UiTheme.drawCard(graphics, px + 18, cardTop, pw - 36, 48, true);
        graphics.text(font, "ИСТОРИЯ НАКАЗАНИЙ", px + 31, cardTop + 8, UiTheme.muted(), shadow);
        graphics.text(font, Integer.toString(PunishLog.recent().size()), px + 31, cardTop + 24, UiTheme.text(), shadow);
        graphics.text(font, "ЗАПИСЕЙ", px + 51 + font.width(Integer.toString(PunishLog.recent().size())),
                cardTop + 25, UiTheme.muted(), shadow);
        graphics.text(font, "NEXIUM / PERSONAL CLIENT",
                px + pw - 20 - font.width("NEXIUM / PERSONAL CLIENT"), py + ph - 18, UiTheme.muted(), shadow);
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
