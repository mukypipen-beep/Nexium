package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private static final String[] ACCENT_NAMES = {"Фиолетовый", "Синий", "Зелёный", "Красный", "Розовый"};
    private final Screen parent;
    private int px, py, pw;
    private final int ph = 372;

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

    private static String onOff(boolean value) { return value ? "вкл" : "выкл"; }

    private void toggle(int index, int y, String label, Runnable action) {
        int gap = 12;
        int bw = (pw - 40 - gap) / 2;
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(px + 20 + (index % 2) * (bw + gap), y, bw, 20).build());
    }

    private void tool(int index, String label, Runnable action) {
        int gap = 12;
        int bw = (pw - 40 - gap) / 2;
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(px + 20 + (index % 2) * (bw + gap), py + 218 + (index / 2) * 27, bw, 20).build());
    }

    private void rebuild() {
        clearWidgets();
        toggle(0, py + 78, "ENG в чате: " + onOff(ModSettings.isEnglishOnChat()),
                () -> ModSettings.setEnglishOnChat(!ModSettings.isEnglishOnChat()));
        toggle(1, py + 78, "Доказательства (сервер): " + onOff(ModSettings.isEvidenceServerEnabled()),
                () -> ModSettings.setEvidenceServerEnabled(!ModSettings.isEvidenceServerEnabled()));
        toggle(0, py + 105, "Доказательства (одиночка): " + onOff(ModSettings.isEvidenceSingleplayerEnabled()),
                () -> ModSettings.setEvidenceSingleplayerEnabled(!ModSettings.isEvidenceSingleplayerEnabled()));
        toggle(0, py + 153, "Тема: " + (RulesScreen.lightTheme ? "светлая" : "тёмная"), () -> {
            RulesScreen.lightTheme = !RulesScreen.lightTheme;
            ModSettings.setLightTheme(RulesScreen.lightTheme);
        });
        toggle(1, py + 153, "Цвет: " + ACCENT_NAMES[ModSettings.getAccent()],
                () -> ModSettings.setAccent(ModSettings.getAccent() + 1));
        tool(0, "Проверка модов", () -> minecraft.gui.setScreen(new ModCheckScreen(this)));
        tool(1, "Статистика наказаний", () -> minecraft.gui.setScreen(new StatisticsScreen(this)));
        tool(2, "Discord webhook", () -> minecraft.gui.setScreen(new DiscordWebhookScreen(this)));
        addRenderableWidget(Button.builder(Component.literal("Дата вайпа"),
                button -> minecraft.gui.setScreen(new WipeDateScreen(this)))
                .bounds(px + 20, py + 299, pw - 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("На главную"),
                button -> NexiumTabs.open(this, NexiumTabs.HOME))
                .bounds(px + 20, py + 335, pw - 40, 20).build());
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
        graphics.text(font, "/ Настройки", px + 18 + font.width("NEXIUM") + 6, py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());
        boolean enabled = ModSettings.isEnabled();
        UiTheme.drawCard(graphics, px + 14, py + 46, pw - 28, 19, false);
        graphics.text(font, "СОСТОЯНИЕ МОДА", px + 22, py + 52, UiTheme.muted(), shadow);
        String state = enabled ? "ВКЛЮЧЁН" : "ВЫКЛЮЧЕН";
        graphics.text(font, state, px + pw - 22 - font.width(state), py + 52,
                enabled ? 0xFF55DD77 : 0xFFFF7777, shadow);
        drawGroup(graphics, "ФУНКЦИИ", py + 64, py + 72, py + 130, shadow);
        drawGroup(graphics, "ВНЕШНИЙ ВИД", py + 139, py + 147, py + 178, shadow);
        drawGroup(graphics, "ИНСТРУМЕНТЫ", py + 200, py + 208, py + 271, shadow);
        graphics.text(font, "Личные настройки сохраняются автоматически", px + 18, py + ph - 17, UiTheme.muted(), shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawGroup(GuiGraphicsExtractor graphics, String title, int titleY, int top, int bottom, boolean shadow) {
        int left = px + 14;
        int right = px + pw - 14;
        UiTheme.drawCard(graphics, left, top, right - left, bottom - top, true);
        graphics.text(font, title, left + 10, titleY, UiTheme.accent(), shadow);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
