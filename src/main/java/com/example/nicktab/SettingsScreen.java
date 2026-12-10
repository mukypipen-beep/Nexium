package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private static final String[] ACCENT_NAMES = {"Фиолетовый", "Синий", "Зелёный", "Красный", "Розовый"};
    private final Screen parent;
    private int px, py, pw, ph;

    private int u(int value) {
        return Math.max(1, (int) Math.round(value * (ph / 372.0)));
    }

    public SettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(460, Math.max(280, width - 24));
        ph = Math.min(372, Math.max(180, height - 24));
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
        }).bounds(px + 20 + (index % 2) * (bw + gap), y, bw, u(20)).build());
    }

    private void toggleWide(int y, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(px + 20, y, pw - 40, u(20)).build());
    }

    private void tool(int index, String label, Runnable action) {
        int gap = 12;
        int bw = (pw - 40 - gap) / 2;
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(px + 20 + (index % 2) * (bw + gap), py + u(276 + (index / 2) * 28), bw, u(20)).build());
    }

    private void rebuild() {
        clearWidgets();
        toggle(0, py + u(84), "ENG в чате: " + onOff(ModSettings.isEnglishOnChat()),
                () -> ModSettings.setEnglishOnChat(!ModSettings.isEnglishOnChat()));
        toggle(1, py + u(84), "Доказательства (сервер): " + onOff(ModSettings.isEvidenceServerEnabled()),
                () -> ModSettings.setEvidenceServerEnabled(!ModSettings.isEvidenceServerEnabled()));
        toggle(0, py + u(112), "Доказательства (одиночка): " + onOff(ModSettings.isEvidenceSingleplayerEnabled()),
                () -> ModSettings.setEvidenceSingleplayerEnabled(!ModSettings.isEvidenceSingleplayerEnabled()));
        toggle(1, py + u(112), "Предметы плашмя: " + onOff(ModSettings.isDroppedItemsFlatEnabled()),
                () -> ModSettings.setDroppedItemsFlatEnabled(!ModSettings.isDroppedItemsFlatEnabled()));
        toggle(0, py + u(140), "↓ Ниже", () -> ModSettings.adjustDroppedItemsHeightOffset(-0.01F));
        toggle(1, py + u(140), "Выше ↑", () -> ModSettings.adjustDroppedItemsHeightOffset(0.01F));
        toggle(0, py + u(180), "Тема: " + (RulesScreen.lightTheme ? "светлая" : "тёмная"), () -> {
            RulesScreen.lightTheme = !RulesScreen.lightTheme;
            ModSettings.setLightTheme(RulesScreen.lightTheme);
        });
        toggle(1, py + u(180), "Цвет: " + ACCENT_NAMES[ModSettings.getAccent()],
                () -> ModSettings.setAccent(ModSettings.getAccent() + 1));
        toggle(0, py + u(208), "Рамка: " + ModSettings.getFrameColorName(),
                () -> ModSettings.setFrameColor(ModSettings.getFrameColorIndex() + 1));
        toggle(0, py + u(248), "Подсказки наказаний: " + onOff(ModSettings.isPunishmentHoverEnabled()),
                () -> ModSettings.setPunishmentHoverEnabled(!ModSettings.isPunishmentHoverEnabled()));
        toggle(1, py + u(248), "Инфо над игроками: " + onOff(ModSettings.isPlayerInfoAboveNameEnabled()),
                () -> ModSettings.setPlayerInfoAboveNameEnabled(!ModSettings.isPlayerInfoAboveNameEnabled()));
        tool(0, "Проверка модов", () -> minecraft.gui.setScreen(new ModCheckScreen(this)));
        tool(1, "Статистика наказаний", () -> minecraft.gui.setScreen(new StatisticsScreen(this)));
        tool(2, "Discord webhook", () -> minecraft.gui.setScreen(new DiscordWebhookScreen(this)));
        tool(3, "Дата вайпа", () -> minecraft.gui.setScreen(new WipeDateScreen(this)));
        addRenderableWidget(Button.builder(Component.literal("На главную"),
                button -> NexiumTabs.open(this, NexiumTabs.HOME))
                .bounds(px + 20, py + u(338), pw - 40, u(20)).build());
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
        graphics.text(font, "NEXIUM", px + 18, py + u(17), UiTheme.accent(), shadow);
        graphics.text(font, "/ Настройки", px + 18 + font.width("NEXIUM") + 6, py + u(17), UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + u(40), px + pw - 12, py + u(41), UiTheme.sep());
        boolean enabled = ModSettings.isEnabled();
        UiTheme.drawCard(graphics, px + 14, py + u(46), pw - 28, u(19), false);
        graphics.text(font, "СОСТОЯНИЕ МОДА", px + 22, py + u(52), UiTheme.muted(), shadow);
        String itemHeight = String.format(java.util.Locale.ROOT, "Высота предметов: %+.2f", ModSettings.getDroppedItemsHeightOffset());
        graphics.text(font, itemHeight, px + (pw - font.width(itemHeight)) / 2, py + u(154), UiTheme.muted(), shadow);
        String state = enabled ? "ВКЛЮЧЁН" : "ВЫКЛЮЧЕН";
        graphics.text(font, state, px + pw - 22 - font.width(state), py + u(52),
                enabled ? 0xFF55DD77 : 0xFFFF7777, shadow);
        drawGroup(graphics, "ФУНКЦИИ", py + u(66), py + u(76), py + u(140), shadow);
        drawGroup(graphics, "ВНЕШНИЙ ВИД", py + u(163), py + u(174), py + u(230), shadow);
        drawGroup(graphics, "ИНСТРУМЕНТЫ", py + u(241), py + u(254), py + u(332), shadow);
        String footer = "Личные настройки сохраняются автоматически";
        graphics.text(font, footer, px + (pw - font.width(footer)) / 2, py + ph - u(10), UiTheme.muted(), shadow);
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
