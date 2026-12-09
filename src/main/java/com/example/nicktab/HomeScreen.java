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
        pw = Math.min(350, Math.max(280, width - 24));
        ph = Math.min(246, Math.max(210, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int gap = 8;
        int bw = (pw - 36 - gap) / 2;
        int left = px + 18;
        int right = left + bw + gap;
        int row1 = py + (int) Math.round(88 * (ph / 246.0));
        int row2 = row1 + (int) Math.round(36 * (ph / 246.0));
        int row3 = row2 + (int) Math.round(36 * (ph / 246.0));
        addRenderableWidget(Button.builder(Component.literal("Правила сервера"),
                b -> NexiumTabs.open(this, NexiumTabs.RULES)).bounds(left, row1, bw, Math.max(20, (int) Math.round(28 * (ph / 246.0)))).build());
        addRenderableWidget(Button.builder(Component.literal("Журнал наказаний"),
                b -> NexiumTabs.open(this, NexiumTabs.JOURNAL)).bounds(right, row1, bw, Math.max(20, (int) Math.round(28 * (ph / 246.0)))).build());
        addRenderableWidget(Button.builder(Component.literal("Скриншоты"),
                b -> NexiumTabs.open(this, NexiumTabs.SCREENSHOTS)).bounds(left, row2, bw, Math.max(20, (int) Math.round(28 * (ph / 246.0)))).build());
        addRenderableWidget(Button.builder(Component.literal("Настройки"),
                b -> NexiumTabs.open(this, NexiumTabs.SETTINGS)).bounds(right, row2, bw, Math.max(20, (int) Math.round(28 * (ph / 246.0)))).build());
        addRenderableWidget(Button.builder(Component.literal("Записи экрана"),
                b -> NexiumTabs.open(this, NexiumTabs.RECORDINGS))
                .bounds(left, row3, pw - 36, Math.max(20, (int) Math.round(28 * (ph / 246.0)))).build());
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
        graphics.text(font, "NEXIUM", px + 18, py + (int) Math.round(18 * (ph / 246.0)), UiTheme.accent(), shadow);
        graphics.text(font, "/ Главная", px + 18 + font.width("NEXIUM") + 7, py + (int) Math.round(18 * (ph / 246.0)), UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + (int) Math.round(40 * (ph / 246.0)), px + pw - 12, py + (int) Math.round(43 * (ph / 246.0)), UiTheme.sep());
        graphics.text(font, "ПАНЕЛЬ УПРАВЛЕНИЯ", px + 18, py + (int) Math.round(53 * (ph / 246.0)), UiTheme.accent(), shadow);
        graphics.text(font, "NEXIUM / PERSONAL CLIENT",
                px + pw - 20 - font.width("NEXIUM / PERSONAL CLIENT"), py + ph - 18, UiTheme.muted(), shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // Start a new topmost stratum: GUI elements are otherwise reordered by overlapping bounds.
        graphics.nextStratum();

        // Draw the complete frame above every other element to prevent gaps and overdraw.
        int frame = ModSettings.getFrameColor();
        int right = px + pw;
        int bottom = py + ph;
        graphics.fill(px - 2, py - 2, right + 2, py, frame);
        graphics.fill(px - 2, bottom, right + 2, bottom + 2, frame);
        graphics.fill(px - 2, py, px, bottom, frame);
        graphics.fill(right, py, right + 2, bottom, frame);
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