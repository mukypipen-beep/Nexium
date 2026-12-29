package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Moderator correction UI for turning an AI false positive or misclassification into a reviewed example. */
public final class AiCorrectionScreen extends Screen {
    private final Screen parent;
    private final String detectionId;
    private EditBox rulesField;
    private EditBox explanationField;
    private boolean detailed;
    private String status = "";

    public AiCorrectionScreen(Screen parent, String detectionId) {
        super(Component.literal("Nexium — исправление AI"));
        this.parent = parent;
        this.detectionId = detectionId == null ? "" : detectionId;
    }

    @Override
    protected void init() {
        AiDetection detection = AiModerationService.activeDetection();
        if (detection == null || !detection.id().equals(detectionId)) {
            minecraft.gui.setScreen(parent);
            return;
        }

        int panelWidth = Math.min(520, width - 28);
        int left = (width - panelWidth) / 2;
        int top = Math.max(24, (height - 260) / 2);
        int fieldWidth = panelWidth - 32;

        rulesField = new EditBox(font, left + 16, top + 118, fieldWidth, 20,
                Component.literal("Правильные пункты, например 2.3+2.4; пусто = нет нарушения"));
        rulesField.setMaxLength(120);
        rulesField.setValue(String.join("+", detection.ruleNumbers()));
        addRenderableWidget(rulesField);

        explanationField = new EditBox(font, left + 16, top + 164, fieldWidth, 20,
                Component.literal("Почему первоначальная классификация была ошибочной"));
        explanationField.setMaxLength(240);
        explanationField.setValue("");
        if (detailed) addRenderableWidget(explanationField);

        addRenderableWidget(Button.builder(Component.literal("Нарушения нет"), button ->
                AiModerationService.saveCorrection(detectionId, List.of(),
                        "Модератор подтвердил отсутствие нарушения"))
                .bounds(left + 16, top + 204, (fieldWidth - 8) / 2, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Сохранить исправление"), button ->
                saveCorrection())
                .bounds(left + 24 + (fieldWidth - 8) / 2, top + 204,
                        (fieldWidth - 8) / 2, 20).build());

        addRenderableWidget(Button.builder(Component.literal(detailed
                        ? "Подробный разбор: ВКЛ" : "Подробный разбор: ВЫКЛ"), button -> {
                    detailed = !detailed;
                    rebuildWidgets();
                }).bounds(left + 16, top + 230, fieldWidth, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"), button ->
                minecraft.gui.setScreen(parent))
                .bounds(left + 16, top + 256, fieldWidth, 20).build());
    }

    private void saveCorrection() {
        String raw = rulesField == null ? "" : rulesField.getValue().trim();
        if (raw.isBlank()) {
            AiModerationService.saveCorrection(detectionId, List.of(),
                    detailed && explanationField != null ? explanationField.getValue() : "Быстрое исправление");
            return;
        }
        LinkedHashSet<String> rules = new LinkedHashSet<>();
        for (String value : raw.split("[+,;\\s]+")) {
            if (!value.isBlank()) rules.add(value.trim());
        }
        String reason = detailed && explanationField != null
                ? explanationField.getValue().trim() : "Быстрое исправление категории модератором";
        if (detailed && reason.isBlank()) {
            status = "Для подробного разбора укажи причину ошибки.";
            return;
        }
        AiModerationService.saveCorrection(detectionId, new ArrayList<>(rules), reason);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        AiDetection detection = AiModerationService.activeDetection();
        int panelWidth = Math.min(520, width - 28);
        int left = (width - panelWidth) / 2;
        int top = Math.max(24, (height - 260) / 2);
        UiTheme.drawPanel(graphics, left, top, panelWidth, 286);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM / Исправление AI", left + 16, top + 10, UiTheme.accent(), shadow);
        if (detection != null && detection.id().equals(detectionId)) {
            graphics.text(font, "Игрок: " + detection.nickname(), left + 16, top + 34, UiTheme.text(), shadow);
            graphics.text(font, "AI предложил: " + String.join("+", detection.ruleNumbers()),
                    left + 16, top + 52, UiTheme.muted(), shadow);
            graphics.text(font, "Сообщение:", left + 16, top + 72, UiTheme.text(), shadow);
            graphics.text(font, clip(detection.latestMessage(), panelWidth - 32),
                    left + 16, top + 88, UiTheme.text(), shadow);
        }
        graphics.text(font, "Правильные правила (2.2+2.3). Оставь пустым, если нарушения нет.",
                left + 16, top + 108, UiTheme.muted(), shadow);
        if (detailed) {
            graphics.text(font, "Причина исправления:", left + 16, top + 146, UiTheme.muted(), shadow);
        }
        if (!status.isBlank()) graphics.text(font, clip(status, panelWidth - 32),
                left + 16, top + 184, 0xFFE5B45B, shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    private String clip(String value, int maxWidth) {
        String line = value == null ? "" : value.replaceAll("\\s+", " ");
        while (!line.isEmpty() && font.width(line + "…") > maxWidth) line = line.substring(0, line.length() - 1);
        return line.isEmpty() ? "…" : line + "…";
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
