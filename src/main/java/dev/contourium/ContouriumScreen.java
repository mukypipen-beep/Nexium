package dev.contourium;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ContouriumScreen extends Screen {
    private final List<Button> buttons = new ArrayList<>();

    public ContouriumScreen() {
        super(Component.literal("Contourium"));
    }

    @Override
    protected void init() {
        buttons.clear();
        int panelW = 380;
        int panelH = 330;
        int left = (width - panelW) / 2;
        int top = Math.max(8, (height - panelH) / 2);
        int center = width / 2;
        int row = top + 48;
        int halfW = 158;

        addButton(center - halfW, row, halfW, "Обводка: " + onOff(ContouriumConfig.enabled),
                b -> { ContouriumConfig.enabled = !ContouriumConfig.enabled; updateToggle(b, "Обводка: ", ContouriumConfig.enabled); });
        addButton(center + 4, row, halfW, "Рентген: " + onOff(ContouriumConfig.xray),
                b -> { ContouriumConfig.xray = !ContouriumConfig.xray; updateToggle(b, "Рентген: ", ContouriumConfig.xray); });

        row += 34;
        addButton(center - halfW, row, 316, "Режим цвета: " + ContouriumConfig.colorModeLabel(),
                b -> {
                    ContouriumConfig.colorMode = ContouriumConfig.ColorMode.values()[
                            Math.floorMod(ContouriumConfig.colorMode.ordinal() + 1, ContouriumConfig.ColorMode.values().length)];
                    b.setMessage(Component.literal("Режим цвета: " + ContouriumConfig.colorModeLabel()));
                    save();
                });

        row += 34;
        addColorSlider(center - halfW, row, 316, 22);

        row += 36;
        addSlider(center - halfW, row, 316, 20, "Толщина", ContouriumConfig.width / 20.0,
                v -> ContouriumConfig.width = Math.max(1, Math.min(20, (int)Math.round(v * 19.0) + 1)), true);

        row += 44;
        addSlider(center - halfW, row, 316, 20, "Прозрачность", ContouriumConfig.opacity,
                v -> ContouriumConfig.opacity = (float)Math.max(0.05, Math.min(1.0, v)), false);

        row += 44;
        addButton(center - halfW, row, halfW, "Пульсация: " + onOff(ContouriumConfig.pulse),
                b -> { ContouriumConfig.pulse = !ContouriumConfig.pulse; b.setMessage(Component.literal("Пульсация: " + onOff(ContouriumConfig.pulse))); save(); });
        addButton(center + 4, row, halfW, "Сохранить и закрыть", b -> onClose());
    }

    private void addButton(int x, int y, int w, String text, java.util.function.Consumer<Button> action) {
        Button button = Button.builder(Component.literal(text), b -> action.accept(b)).bounds(x, y, w, 22).build();
        buttons.add(button);
        addRenderableWidget(button);
    }

    private void addColorSlider(int x, int y, int w, int h) {
        double initial = ContouriumConfig.paletteIndex / (double)(ContouriumConfig.paletteSize() - 1);
        AbstractSliderButton slider = new AbstractSliderButton(x, y, w, h, Component.empty(), initial) {
            private int selectedIndex() {
                return Math.max(0, Math.min(ContouriumConfig.paletteSize() - 1,
                        (int)Math.round(value * (ContouriumConfig.paletteSize() - 1))));
            }

            @Override
            protected void updateMessage() {
                int index = selectedIndex();
                Component label = Component.literal("Цвет: ")
                        .append(Component.literal(ContouriumConfig.paletteColorName(index))
                                .withStyle(style -> style.withColor(ContouriumConfig.paletteColorRgb(index))));
                setMessage(label);
            }

            @Override
            protected void applyValue() {
                ContouriumConfig.setPaletteIndex(selectedIndex());
                updateMessage();
                save();
            }
        };
        addRenderableWidget(slider);
    }

    private void addSlider(int x, int y, int w, int h, String name, double initial,
                           java.util.function.DoubleConsumer apply, boolean integer) {
        AbstractSliderButton slider = new AbstractSliderButton(x, y, w, h, Component.literal(name), initial) {
            @Override
            protected void updateMessage() {
                String valueText = integer
                        ? Integer.toString(Math.max(1, Math.min(20, (int)Math.round(value * 19.0) + 1))) + " px"
                        : Math.round(Math.max(0.05, value) * 100) + "%";
                setMessage(Component.literal(name + ": " + valueText));
            }

            @Override
            protected void applyValue() {
                apply.accept(value);
                save();
            }
        };
        addRenderableWidget(slider);
    }

    private static void updateToggle(Button b, String prefix, boolean enabled) {
        b.setMessage(Component.literal(prefix + onOff(enabled)));
        save();
    }

    private static String onOff(boolean value) { return value ? "ВКЛ" : "ВЫКЛ"; }
    private static void save() { ContouriumConfig.save(); }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int panelW = 380;
        int panelH = 330;
        int left = (width - panelW) / 2;
        int top = Math.max(8, (height - panelH) / 2);
        graphics.fill(0, 0, width, height, 0xC0101420);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF01B2433);
        graphics.fill(left, top, left + panelW, top + 2, 0xFF55D6FF);
        graphics.centeredText(font, "CONTOURIUM", width / 2, top + 12, 0xFFFFFFFF);
        graphics.centeredText(font, "Цвет и остальные параметры применяются сразу", width / 2,
                top + panelH - 28, 0xFFB8C5D6);
        super.extractRenderState(graphics);
    }
}
