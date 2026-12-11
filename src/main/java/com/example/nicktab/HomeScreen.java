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
        pw = Math.min(420, Math.max(1, width - 24));
        ph = Math.min(286, Math.max(1, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        int gap = 10;
        int side = 20;
        int buttonWidth = Math.max(1, (pw - side * 2 - gap) / 2);
        int buttonHeight = 28;
        int left = px + side;
        int right = left + buttonWidth + gap;
        int row1 = py + 82;
        int row2 = row1 + buttonHeight + 10;
        int row3 = row2 + buttonHeight + 10;

        addRenderableWidget(Button.builder(Component.literal("Правила сервера"),
                b -> NexiumTabs.open(this, NexiumTabs.RULES))
                .bounds(left, row1, buttonWidth, buttonHeight).build());
        addRenderableWidget(Button.builder(Component.literal("Журнал наказаний"),
                b -> NexiumTabs.open(this, NexiumTabs.JOURNAL))
                .bounds(right, row1, buttonWidth, buttonHeight).build());
        addRenderableWidget(Button.builder(Component.literal("Скриншоты"),
                b -> NexiumTabs.open(this, NexiumTabs.SCREENSHOTS))
                .bounds(left, row2, buttonWidth, buttonHeight).build());
        addRenderableWidget(Button.builder(Component.literal("Настройки"),
                b -> NexiumTabs.open(this, NexiumTabs.SETTINGS))
                .bounds(right, row2, buttonWidth, buttonHeight).build());
        addRenderableWidget(Button.builder(Component.literal("Записи экрана"),
                b -> NexiumTabs.open(this, NexiumTabs.RECORDINGS))
                .bounds(left, row3, pw - side * 2, buttonHeight).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x88000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = false;
        graphics.text(font, "NEXIUM", px + 20, py + 19, UiTheme.accent(), shadow);
        graphics.text(font, "/ Главная", px + 20 + font.width("NEXIUM") + 8,
                py + 19, UiTheme.muted(), shadow);
        graphics.text(font, "БЫСТРЫЙ ДОСТУП", px + 20, py + 58, UiTheme.muted(), shadow);
        String footer = "PERSONAL MODERATION CLIENT";
        graphics.text(font, footer, px + pw - 20 - font.width(footer),
                py + ph - 17, UiTheme.muted(), shadow);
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
