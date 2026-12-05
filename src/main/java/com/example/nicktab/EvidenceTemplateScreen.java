package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class EvidenceTemplateScreen extends Screen {
    private static final String[] LABELS = {
            "Строка 1", "Строка 2", "Строка 3", "Строка 4"
    };

    private final Screen parent;
    private final EditBox[] lines = new EditBox[4];

    private int px;
    private int py;
    private int pw;
    private int ph;
    private String validationMessage = "";

    public EvidenceTemplateScreen(Screen parent) {
        super(Component.literal("Nexium - Evidence Template"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.max(460, Math.min(width - 24, 600));
        ph = Math.min(330, height - 20);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        clearWidgets();

        String[] saved = ModSettings.getEvidenceTemplate().split("\n", -1);

        for (int i = 0; i < 4; i++) {
            int y = py + 68 + i * 27;

            lines[i] = new EditBox(
                    font, px + 112, y, pw - 134, 20,
                    Component.literal(LABELS[i])
            );
            lines[i].setMaxLength(240);
            lines[i].setValue(i < saved.length ? saved[i] : "");
            addRenderableWidget(lines[i]);
        }

        int buttonY = py + ph - 30;
        int gap = 8;
        int buttonWidth = (pw - 40 - gap * 2) / 3;

        addRenderableWidget(Button.builder(
                Component.literal("Сохранить"),
                button -> saveTemplate()
        ).bounds(px + 12, buttonY, buttonWidth, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Сбросить"),
                button -> resetTemplate()
        ).bounds(px + 20 + buttonWidth, buttonY, buttonWidth, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent)
        ).bounds(px + 28 + buttonWidth * 2, buttonY, buttonWidth, 20).build());
    }

    private String getEditedTemplate() {
        return String.join("\n",
                lines[0].getValue(),
                lines[1].getValue(),
                lines[2].getValue(),
                lines[3].getValue()
        );
    }

    private void saveTemplate() {
        String value = getEditedTemplate();
        String error = ModSettings.validateEvidenceTemplate(value);

        if (error != null) {
            validationMessage = error;
            return;
        }

        ModSettings.setEvidenceTemplate(value);
        minecraft.gui.setScreen(parent);
    }

    private void resetTemplate() {
        String[] defaults = ModSettings.getDefaultEvidenceTemplate().split("\n", -1);

        for (int i = 0; i < 4; i++) {
            lines[i].setValue(defaults[i]);
        }

        validationMessage = "Стандартный шаблон загружен. Нажми «Сохранить».";
    }

    private String buildPreview() {
        return getEditedTemplate()
                .replace("{ник}", "Nethrly_Hil")
                .replace("{ранг}", "[Admin]")
                .replace("{нарушитель}", "Player123")
                .replace("{срок}", "7d")
                .replace("{причина}", "Flood");
    }
    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();

        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        graphics.text(
                font, "/  Шаблон доказательств",
                px + 18 + font.width("NEXIUM") + 6,
                py + 17, UiTheme.muted(), shadow
        );

        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        graphics.text(
                font, "Переменные: {ник} {ранг} {нарушитель} {срок} {причина}",
                px + 18, py + 49, UiTheme.muted(), shadow
        );

        for (int i = 0; i < 4; i++) {
            graphics.text(
                    font, LABELS[i],
                    px + 18, py + 74 + i * 27,
                    UiTheme.text(), shadow
            );
        }

        graphics.text(
                font, "Предпросмотр:",
                px + 18, py + 184, UiTheme.accent(), shadow
        );

        String preview = buildPreview();
        String[] previewLines = preview.split("\n", -1);

        for (int i = 0; i < Math.min(4, previewLines.length); i++) {
            graphics.text(
                    font, previewLines[i],
                    px + 18, py + 201 + i * 13,
                    UiTheme.text(), shadow
            );
        }

        if (!validationMessage.isEmpty()) {
            graphics.text(
                    font, validationMessage,
                    px + 18, py + ph - 48,
                    0xFFFF7777, shadow
            );
        }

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