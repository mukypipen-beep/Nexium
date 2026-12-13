package dev.contourium;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ContouriumScreen extends Screen {
    private final List<Button> settingButtons = new ArrayList<>();
    private final List<Supplier<String>> labels = new ArrayList<>();

    public ContouriumScreen() {
        super(Component.literal("Contourium"));
    }

    @Override
    protected void init() {
        settingButtons.clear();
        labels.clear();

        int panelW = 340;
        int panelH = 270;
        int left = (this.width - panelW) / 2;
        int top = Math.max(12, (this.height - panelH) / 2);
        int x = this.width / 2 - 140;
        int y = top + 35;
        int w = 280;

        addSettingButton(x, y, w,
                () -> "Обводка: " + (ContouriumConfig.enabled ? "ВКЛ" : "ВЫКЛ"),
                () -> ContouriumConfig.enabled = !ContouriumConfig.enabled);
        addSettingButton(x, y + 25, w,
                () -> "Видимость: " + (ContouriumConfig.xray ? "РЕНТГЕН" : "ОБЫЧНАЯ"),
                () -> ContouriumConfig.xray = !ContouriumConfig.xray);
        addSettingButton(x, y + 50, w,
                () -> "Цветовой режим: " + ContouriumConfig.colorLabel(),
                () -> ContouriumConfig.colorMode = ContouriumConfig.ColorMode.values()[
                        (ContouriumConfig.colorMode.ordinal() + 1) % ContouriumConfig.ColorMode.values().length]);
        addSettingButton(x, y + 75, w,
                () -> "Следующий цвет: " + ContouriumConfig.hexColor,
                ContouriumConfig::nextPreset);
        addSettingButton(x, y + 100, w,
                () -> "Толщина: " + ContouriumConfig.width + " px",
                () -> ContouriumConfig.width = ContouriumConfig.width >= 20 ? 1 : ContouriumConfig.width + 1);
        addSettingButton(x, y + 125, w,
                () -> "Прозрачность: " + Math.round(ContouriumConfig.opacity * 100) + "%",
                () -> ContouriumConfig.opacity = ContouriumConfig.opacity <= 0.15f
                        ? 1.0f : Math.max(0.05f, ContouriumConfig.opacity - 0.1f));
        addSettingButton(x, y + 150, w,
                () -> "Пульсация: " + (ContouriumConfig.pulse ? "ВКЛ" : "ВЫКЛ"),
                () -> ContouriumConfig.pulse = !ContouriumConfig.pulse);
        addSettingButton(x, y + 175, w,
                () -> "Сохранить и закрыть", this::onClose);
    }

    private void addSettingButton(int x, int y, int w,
                                  Supplier<String> label, Runnable action) {
        labels.add(label);
        Button button = Button.builder(Component.literal(label.get()), ignored -> {
            action.run();
            ContouriumConfig.save();
            refreshButtonLabels();
        }).bounds(x, y, w, 20).build();
        settingButtons.add(button);
        this.addRenderableWidget(button);
    }

    private void refreshButtonLabels() {
        for (int i = 0; i < settingButtons.size(); i++) {
            settingButtons.get(i).setMessage(Component.literal(labels.get(i).get()));
        }
    }

    @Override
    public void onClose() {
        ContouriumConfig.save();
        super.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int panelW = 340;
        int panelH = 270;
        int left = (this.width - panelW) / 2;
        int top = Math.max(12, (this.height - panelH) / 2);

        graphics.fill(0, 0, this.width, this.height, 0xC0101420);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF01B2433);
        graphics.fill(left, top, left + panelW, top + 2, 0xFF55D6FF);
        graphics.centeredText(this.font, "CONTOURIUM", this.width / 2, top + 10, 0xFFFFFFFF);
        graphics.centeredText(this.font, "Нажимай кнопки, чтобы менять параметры", this.width / 2,
                top + panelH - 25, 0xFFB8C5D6);
        graphics.centeredText(this.font, "Бинд: Настройки → Управление → Назначение клавиш → Разное",
                this.width / 2, top + panelH - 12, 0xFF8FA3BA);

        // Draw the vanilla widgets after the panel so they remain clickable and visible.
        super.extractRenderState(graphics);
    }
}
