package dev.contourium;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ContouriumScreen extends Screen {
    public ContouriumScreen() { super(Component.literal("Contourium")); }

    @Override
    protected void init() {
        int x = this.width / 2 - 115;
        int y = Math.max(32, (this.height - 190) / 2);
        int w = 230;
        addSettingButton(x, y, w, () -> "Обводка: " + (ContouriumConfig.enabled ? "ВКЛ" : "ВЫКЛ"),
                () -> ContouriumConfig.enabled = !ContouriumConfig.enabled);
        addSettingButton(x, y + 25, w, () -> "Видимость: " + (ContouriumConfig.xray ? "РЕНТГЕН*" : "ОБЫЧНАЯ"),
                () -> ContouriumConfig.xray = !ContouriumConfig.xray);
        addSettingButton(x, y + 50, w, () -> "Цвет: " + ContouriumConfig.colorLabel(),
                () -> ContouriumConfig.colorMode = ContouriumConfig.ColorMode.values()[
                        (ContouriumConfig.colorMode.ordinal() + 1) % ContouriumConfig.ColorMode.values().length]);
        addSettingButton(x, y + 75, w, () -> "HEX / палитра: " + ContouriumConfig.hexColor,
                ContouriumConfig::nextPreset);
        addSettingButton(x, y + 100, w, () -> "Толщина: " + ContouriumConfig.width + " px",
                () -> ContouriumConfig.width = ContouriumConfig.width >= 20 ? 1 : ContouriumConfig.width + 1);
        addSettingButton(x, y + 125, w, () -> "Прозрачность: " + Math.round(ContouriumConfig.opacity * 100) + "%",
                () -> ContouriumConfig.opacity = ContouriumConfig.opacity <= 0.15f ? 1.0f : ContouriumConfig.opacity - 0.1f);
        addSettingButton(x, y + 150, w, () -> "Пульсация: " + (ContouriumConfig.pulse ? "ВКЛ" : "ВЫКЛ"),
                () -> ContouriumConfig.pulse = !ContouriumConfig.pulse);
        addSettingButton(x, y + 175, w, () -> "Сохранить и закрыть", this::onClose);
    }

    private void addSettingButton(int x, int y, int w, java.util.function.Supplier<String> label, Runnable action) {
        this.addRenderableWidget(new Button(
                x, y, w, 20, Component.literal(label.get()),
                button -> {
                    action.run();
                    ContouriumConfig.save();
                    this.rebuildWidgets();
                },
                supplier -> (MutableComponent)supplier.get()
        ));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0xC0101420);
        int panelW = 280, panelH = 225;
        int left = (this.width - panelW) / 2;
        int top = Math.max(24, (this.height - panelH) / 2);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF01B2433);
        graphics.fill(left, top, left + panelW, top + 2, 0xFF55D6FF);
        graphics.centeredText(this.font, "CONTOURIUM", this.width / 2, top + 10, 0xFFFFFFFF);
        graphics.centeredText(this.font, "* Экспериментальный режим", this.width / 2, top + panelH - 14, 0xFF9CAEC2);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
