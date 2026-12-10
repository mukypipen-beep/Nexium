package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public final class DroppedItemsSettingsScreen extends Screen {
    private final Screen parent;
    private int px, py, pw, ph;

    private int u(int value) {
        return Math.max(1, (int) Math.round(value * (ph / 230.0)));
    }

    public DroppedItemsSettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Dropped Items"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(460, Math.max(280, width - 24));
        ph = Math.min(230, Math.max(190, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        clearWidgets();

        double normalized = (ModSettings.getDroppedItemsHeightOffset() + 0.10D) / 0.20D;
        addRenderableWidget(new HeightSlider(
                px + 20, py + u(105), pw - 40, u(20), normalized));

        addRenderableWidget(Button.builder(
                Component.literal("Предметы плашмя: " + stateText()),
                button -> {
                    ModSettings.setDroppedItemsFlatEnabled(!ModSettings.isDroppedItemsFlatEnabled());
                    button.setMessage(Component.literal("Предметы плашмя: " + stateText()));
                }).bounds(px + 20, py + u(151), pw - 40, u(20)).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent))
                .bounds(px + 20, py + ph - u(32), pw - 40, u(20)).build());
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
        graphics.text(font, "NEXIUM", px + 18, py + u(17), UiTheme.accent(), shadow);
        graphics.text(font, "/ Предметы", px + 18 + font.width("NEXIUM") + 6,
                py + u(17), UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + u(40), px + pw - 12, py + u(41), UiTheme.sep());

        UiTheme.drawCard(graphics, px + 14, py + u(55), pw - 28, u(105), true);
        graphics.text(font, "Смещение высоты предметов",
                px + 22, py + u(68), UiTheme.text(), shadow);
        graphics.text(font, "От −0,10 до +0,10 блока",
                px + 22, py + u(84), UiTheme.muted(), shadow);
        graphics.text(font, "−0,10", px + 20, py + u(132), UiTheme.muted(), shadow);
        String maximum = "+0,10";
        graphics.text(font, maximum, px + pw - 20 - font.width(maximum),
                py + u(132), UiTheme.muted(), shadow);

        String status = ModSettings.isDroppedItemsFlatEnabled()
                ? "Отображение предметов включено"
                : "Отображение предметов выключено";
        graphics.text(font, status, px + (pw - font.width(status)) / 2,
                py + u(184), ModSettings.isDroppedItemsFlatEnabled() ? 0xFF55DD77 : UiTheme.muted(), shadow);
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
