package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private static final String[] ACCENT_NAMES = {"Золото", "Синий", "Зелёный", "Красный", "Розовый"};

    private final Screen parent;
    private int px;
    private int py;
    private int pw;
    private final int ph = 278;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.max(400, Math.min(width - 24, 460));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rebuild();
    }

    private static String onOff(boolean value) {
        return value ? "вкл" : "выкл";
    }

    private void toggle(int index, String label, Runnable action) {
        int gap = 14;
        int bw = (pw - 32 - gap) / 2;
        int col = index % 2;
        int row = index / 2;
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(px + 16 + col * (bw + gap), py + 66 + row * 28, bw, 20).build());
    }

    private void rebuild() {
        clearWidgets();

        toggle(0, "ENG в чате: " + onOff(ModSettings.isEnglishOnChat()),
            () -> ModSettings.setEnglishOnChat(!ModSettings.isEnglishOnChat()));

        toggle(1, "Доказательства: " + onOff(ModSettings.isEvidenceEnabled()),
            () -> ModSettings.setEvidenceEnabled(!ModSettings.isEvidenceEnabled()));

        toggle(2, "Тема: " + (RulesScreen.lightTheme ? "светлая" : "тёмная"), () -> {
            RulesScreen.lightTheme = !RulesScreen.lightTheme;
            ModSettings.setLightTheme(RulesScreen.lightTheme);
        });

        toggle(3, "Цвет: " + ACCENT_NAMES[ModSettings.getAccent()],
            () -> ModSettings.setAccent(ModSettings.getAccent() + 1));

        int gap = 14;
        int bw = (pw - 32 - gap) / 2;
        int leftX = px + 16;
        int rightX = leftX + bw + gap;

        addRenderableWidget(Button.builder(
                Component.literal("Проверка модов"),
                button -> minecraft.gui.setScreen(new ModCheckScreen(this))
        ).bounds(leftX, py + 128, bw, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Шаблон доказательств"),
                button -> minecraft.gui.setScreen(new EvidenceTemplateScreen(this))
        ).bounds(rightX, py + 128, bw, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Статистика наказаний"),
                button -> minecraft.gui.setScreen(new StatisticsScreen(this))
        ).bounds(leftX, py + 156, bw, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Discord webhook"),
                button -> minecraft.gui.setScreen(new DiscordWebhookScreen(this))
        ).bounds(rightX, py + 156, bw, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Дата вайпа"),
                button -> minecraft.gui.setScreen(new WipeDateScreen(this))
        ).bounds(leftX, py + 184, bw, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Назад"),
                button -> minecraft.gui.setScreen(parent)
        ).bounds(leftX, py + 212, pw - 32, 20).build());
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

        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        graphics.text(font, "/  Настройки", px + 18 + font.width("NEXIUM") + 6, py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        boolean modEnabled = ModSettings.isEnabled();
        graphics.text(font,
            "Мод: " + (modEnabled ? "Включён" : "Выключен"),
            px + 18, py + 47,
            modEnabled ? 0xFF55DD77 : 0xFFFF5555, shadow);

        graphics.text(font, "Файл: config/nicktab-settings.properties",
            px + 18, py + ph - 18, UiTheme.muted(), shadow);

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