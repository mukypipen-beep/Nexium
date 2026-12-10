package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public final class DroppedItemsSettingsScreen extends Screen {
    private static final int BASE_WIDTH = 480;
    private static final int BASE_HEIGHT = 250;

    private final Screen parent;
    private int px, py, pw, ph;
    private double scale;

    private int u(int value) {
        return Math.max(1, (int) Math.round(value * scale));
    }

    public DroppedItemsSettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Dropped Items"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        scale = Math.min(1.0D, Math.min((width - 24.0D) / BASE_WIDTH,
                (height - 24.0D) / BASE_HEIGHT));
        scale = Math.max(0.76D, scale);
        pw = Math.min(BASE_WIDTH, Math.max(300, width - 24));
        ph = Math.min(BASE_HEIGHT, Math.max(210, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        clearWidgets();

        double normalized = (ModSettings.getDroppedItemsHeightOffset() + 0.10D) / 0.20D;
        addRenderableWidget(new HeightSlider(
                px + u(24), py + u(104), pw - u(48), u(20), normalized));

        addRenderableWidget(Button.builder(
                Component.literal("Предметы плашмя: " + stateText()),
                button -> {
                    ModSettings.setDroppedItemsFlatEnabled(!ModSettings.isDroppedItemsFlatEnabled());
                    button.setMessage(Component.literal("Предметы плашмя: " + stateText()));
                }).bounds(px + u(24), py + u(174), pw - u(48), u(22)).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent))
                .bounds(px + u(24), py + ph - u(34), pw - u(48), u(22)).build());
    }

    private static String stateText() {
        return ModSettings.isDroppedItemsFlatEnabled() ? "ВКЛ" : "ВЫКЛ";
    }

    private final class HeightSlider extends AbstractSliderButton {
        private HeightSlider(int x, int y, int width, int height, double value) {
            super(x, y, width, height, Component.empty(), Math.max(0.0D, Math.min(1.0D, value)));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            float offset = (float) Math.round((-0.10D + value * 0.20D) * 100.0D) / 100.0F;
            setMessage(Component.literal(String.format(Locale.ROOT, "Высота предметов: %+.2f", offset)));
        }

        @Override
        protected void applyValue() {
            float offset = (float) (-0.10D + value * 0.20D);
            ModSettings.setDroppedItemsHeightOffset(offset);
        }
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
        graphics.text(font, "NEXIUM", px + u(20), py + u(19), UiTheme.accent(), shadow);
        graphics.text(font, "/ Предметы", px + u(20) + font.width("NEXIUM") + u(7),
                py + u(19), UiTheme.muted(), shadow);
        graphics.fill(px + u(14), py + u(44), px + pw - u(14), py + u(45), UiTheme.sep());

        int cardX = px + u(16);
        int cardW = pw - u(32);
        UiTheme.drawCard(graphics, cardX, py + u(58), cardW, u(88), true);
        graphics.text(font, "ВЫСОТА И ПОЛОЖЕНИЕ", cardX + u(12), py + u(69),
                UiTheme.accent(), shadow);
        graphics.text(font, "Точная настройка положения лежащих предметов",
                cardX + u(12), py + u(85), UiTheme.muted(), shadow);
        String minimum = "−0,10";
        String maximum = "+0,10";
        graphics.text(font, minimum, cardX + u(12), py + u(130), UiTheme.muted(), shadow);
        graphics.text(font, maximum, cardX + cardW - u(12) - font.width(maximum),
                py + u(130), UiTheme.muted(), shadow);

        UiTheme.drawCard(graphics, cardX, py + u(156), cardW, u(50), true);
        graphics.text(font, "РЕЖИМ ОТОБРАЖЕНИЯ", cardX + u(12), py + u(163),
                UiTheme.accent(), shadow);
        String status = ModSettings.isDroppedItemsFlatEnabled()
                ? "Предметы отображаются плашмя"
                : "Стандартное отображение предметов";
        graphics.text(font, status, cardX + u(12), py + u(187),
                ModSettings.isDroppedItemsFlatEnabled() ? 0xFF55DD77 : UiTheme.muted(), shadow);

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
