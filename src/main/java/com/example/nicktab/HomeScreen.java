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
        ph = 250;
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int gap = 12;
        int bw = (pw - 40 - gap) / 2;
        int left = px + 20;
        int right = left + bw + gap;
        int row1 = py + 104;
        int row2 = row1 + 34;
        addRenderableWidget(Button.builder(Component.literal("Правила сервера"),
                b -> NexiumTabs.open(this, NexiumTabs.RULES)).bounds(left, row1, bw, 26).build());
        addRenderableWidget(Button.builder(Component.literal("Журнал наказаний"),
                b -> NexiumTabs.open(this, NexiumTabs.JOURNAL)).bounds(right, row1, bw, 26).build());
        addRenderableWidget(Button.builder(Component.literal("Скриншоты"),
                b -> NexiumTabs.open(this, NexiumTabs.SCREENSHOTS)).bounds(left, row2, bw, 26).build());
        addRenderableWidget(Button.builder(Component.literal("Настройки"),
                b -> NexiumTabs.open(this, NexiumTabs.SETTINGS)).bounds(right, row2, bw, 26).build());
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
        graphics.text(font, "ЛИЧНАЯ ПАНЕЛЬ", px + 20, py + 59, UiTheme.accent(), shadow);
        graphics.text(font, "Быстрый доступ к разделам Nexium", px + 20, py + 76, UiTheme.muted(), shadow);
        graphics.fill(px + 20, py + 174, px + pw - 20, py + 208, UiTheme.light() ? 0x22000000 : 0x33000000);
        graphics.fill(px + 20, py + 174, px + 23, py + 208, UiTheme.accent());
        graphics.text(font, "Записей в журнале: " + PunishLog.recent().size(), px + 31, py + 187, UiTheme.text(), shadow);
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
