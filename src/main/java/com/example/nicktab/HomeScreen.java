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
        pw = Math.min(390, Math.max(300, width - 24));
        ph = Math.min(290, Math.max(250, height - 40));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int gap = 12;
        int bw = (pw - 40 - gap) / 2;
        int left = px + 20;
        int right = left + bw + gap;
        int row1 = py + 112;
        int row2 = row1 + 42;
        addRenderableWidget(Button.builder(Component.literal("Правила сервера"),
                b -> NexiumTabs.open(this, NexiumTabs.RULES)).bounds(left, row1, bw, 30).build());
        addRenderableWidget(Button.builder(Component.literal("Журнал наказаний"),
                b -> NexiumTabs.open(this, NexiumTabs.JOURNAL)).bounds(right, row1, bw, 30).build());
        addRenderableWidget(Button.builder(Component.literal("Скриншоты"),
                b -> NexiumTabs.open(this, NexiumTabs.SCREENSHOTS)).bounds(left, row2, bw, 30).build());
        addRenderableWidget(Button.builder(Component.literal("Настройки"),
                b -> NexiumTabs.open(this, NexiumTabs.SETTINGS)).bounds(right, row2, bw, 30).build());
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
        graphics.text(font, "NEXIUM", px + 20, py + 18, UiTheme.accent(), shadow);
        graphics.text(font, "/ Главная", px + 20 + font.width("NEXIUM") + 7, py + 18, UiTheme.muted(), shadow);
        graphics.fill(px + 14, py + 42, px + pw - 14, py + 43, UiTheme.sep());
        graphics.text(font, "ЛИЧНОЕ ПРОСТРАНСТВО", px + 20, py + 59, UiTheme.accent(), shadow);
        graphics.text(font, "Выбери раздел для продолжения", px + 20, py + 78, UiTheme.muted(), shadow);
        int cardTop = py + 204;
        graphics.fill(px + 20, cardTop, px + pw - 20, cardTop + 42,
                UiTheme.light() ? 0x22000000 : 0x33000000);
        graphics.fill(px + 20, cardTop, px + 23, cardTop + 42, UiTheme.accent());
        graphics.text(font, "Записей в журнале", px + 32, cardTop + 8, UiTheme.muted(), shadow);
        graphics.text(font, Integer.toString(PunishLog.recent().size()), px + 32, cardTop + 23, UiTheme.text(), shadow);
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
