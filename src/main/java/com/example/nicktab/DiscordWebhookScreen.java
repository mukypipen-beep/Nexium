package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class DiscordWebhookScreen extends Screen {
    private final Screen parent;
    private EditBox webhookField;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private String status = "";

    private int u(int value) { return Math.max(1, (int) Math.round(value * (ph / 210.0))); }

    public DiscordWebhookScreen(Screen parent) {
        super(Component.literal("Nexium - Discord Webhook"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(560, Math.max(280, width - 24));
        ph = Math.min(210, Math.max(170, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        clearWidgets();

        webhookField = new EditBox(
                font, px + 18, py + u(84), pw - 36, 20,
                Component.literal("Discord webhook URL")
        );
        webhookField.setMaxLength(500);
        webhookField.setValue(ModSettings.getDiscordWebhookUrl());
        addRenderableWidget(webhookField);

        int gap = 8;
        int bw = (pw - 36 - gap * 2) / 3;
        int y = py + ph - u(32);

        addRenderableWidget(Button.builder(
                Component.literal("Сохранить"),
                button -> save()
        ).bounds(px + 18, y, bw, u(20)).build());

        addRenderableWidget(Button.builder(
                Component.literal("Тест"),
                button -> test()
        ).bounds(px + 18 + bw + gap, y, bw, u(20)).build());

        addRenderableWidget(Button.builder(
                Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent)
        ).bounds(px + 18 + (bw + gap) * 2, y, bw, u(20)).build());
    }

    private void save() {
        String value = webhookField.getValue().trim();
        if (!ModSettings.isValidDiscordWebhookUrl(value)) {
            status = "Неверная ссылка. Нужен Discord webhook URL.";
            return;
        }

        ModSettings.setDiscordWebhookUrl(value);
        status = value.isBlank()
                ? "Webhook не задан. Автоотправка отключена."
                : "Webhook сохранён. Автоотправка включена.";
    }

    private void test() {
        String value = webhookField.getValue().trim();
        if (!ModSettings.isValidDiscordWebhookUrl(value) || value.isBlank()) {
            status = "Сначала вставь корректную ссылку webhook.";
            return;
        }

        // Testing the webhook also saves it. Automatic evidence sending reads
        // the persisted setting, not the text currently sitting in this field.
        ModSettings.setDiscordWebhookUrl(value);
        status = "Webhook сохранён. Отправляю тест...";
        Thread worker = new Thread(() -> {
            String result;
            try {
                DiscordWebhook.sendTest(value);
                result = "Тестовое сообщение отправлено в Discord.";
            } catch (Exception error) {
                result = "Ошибка Discord: " + error.getClass().getSimpleName();
            }
            String finalResult = result;
            Minecraft.getInstance().execute(() -> status = finalResult);
        }, "nexium-discord-test");
        worker.setDaemon(true);
        worker.start();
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
        graphics.text(font, "/  Discord webhook",
                px + 18 + font.width("NEXIUM") + 6,
                py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        graphics.text(font, "Вставь webhook нужного Discord-канала:",
                px + 18, py + u(57), UiTheme.text(), shadow);
        graphics.text(font, "Ссылка хранится локально в config. Не передавай её другим.",
                px + 18, py + u(112), UiTheme.muted(), shadow);

        if (!status.isBlank()) {
            graphics.text(font, status, px + 18, py + u(140),
                    status.startsWith("Ошибка") || status.startsWith("Невер")
                            ? 0xFFFF7777 : UiTheme.accent(), shadow);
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
