package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private static final String[] ACCENT_NAMES = {"Фиолетовый", "Синий", "Зелёный", "Красный", "Розовый"};
    private final Screen parent;
    private int px, py, pw, ph;
    private int leftX, rightX, colWidth, rowHeight;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(650, Math.max(1, width - 24));
        ph = Math.min(420, Math.max(1, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        leftX = px + 16;
        rightX = px + pw / 2 + 6;
        colWidth = Math.max(1, (pw - 38) / 2);
        rowHeight = 22;
        rebuild();
    }

    private static String onOff(boolean value) { return value ? "ВКЛ" : "ВЫКЛ"; }

    private void addToggle(int x, int y, int w, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(x, y, w, rowHeight).build());
    }

    private void addTool(int x, int y, int w, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(x, y, w, rowHeight).build());
    }

    private void rebuild() {
        clearWidgets();
        int leftW = colWidth;
        int rightW = colWidth;
        int top = py + 66;
        int gap = 8;
        int inner = 10;

        int featureY = top + 22;
        addToggle(leftX + inner, featureY, leftW - inner * 2,
                "ENG в чате  ·  " + onOff(ModSettings.isEnglishOnChat()),
                () -> ModSettings.setEnglishOnChat(!ModSettings.isEnglishOnChat()));
        addToggle(leftX + inner, featureY + 26, leftW - inner * 2,
                "Доказательства на сервере  ·  " + onOff(ModSettings.isEvidenceServerEnabled()),
                () -> ModSettings.setEvidenceServerEnabled(!ModSettings.isEvidenceServerEnabled()));
        addToggle(leftX + inner, featureY + 52, leftW - inner * 2,
                "Доказательства в одиночке  ·  " + onOff(ModSettings.isEvidenceSingleplayerEnabled()),
                () -> ModSettings.setEvidenceSingleplayerEnabled(!ModSettings.isEvidenceSingleplayerEnabled()));
        addToggle(leftX + inner, featureY + 78, leftW - inner * 2,
                "Подсказки наказаний  ·  " + onOff(ModSettings.isPunishmentHoverEnabled()),
                () -> ModSettings.setPunishmentHoverEnabled(!ModSettings.isPunishmentHoverEnabled()));
        addToggle(leftX + inner, featureY + 104, leftW - inner * 2,
                "Инфо над игроками  ·  " + onOff(ModSettings.isPlayerInfoAboveNameEnabled()),
                () -> ModSettings.setPlayerInfoAboveNameEnabled(!ModSettings.isPlayerInfoAboveNameEnabled()));

        int appearanceY = top + 22;
        addToggle(rightX + inner, appearanceY, rightW - inner * 2,
                "Тема  ·  " + (RulesScreen.lightTheme ? "Светлая" : "Тёмная"), () -> {
                    RulesScreen.lightTheme = !RulesScreen.lightTheme;
                    ModSettings.setLightTheme(RulesScreen.lightTheme);
                });
        addToggle(rightX + inner, appearanceY + 26, rightW - inner * 2,
                "Акцент  ·  " + ACCENT_NAMES[ModSettings.getAccent()],
                () -> ModSettings.setAccent(ModSettings.getAccent() + 1));
        addToggle(rightX + inner, appearanceY + 52, rightW - inner * 2,
                "Рамка  ·  " + ModSettings.getFrameColorName(),
                () -> ModSettings.setFrameColor(ModSettings.getFrameColorIndex() + 1));
        addTool(rightX + inner, appearanceY + 78, rightW - inner * 2,
                "Настроить предметы", () -> minecraft.gui.setScreen(new DroppedItemsSettingsScreen(this)));

        int toolsY = py + 246;
        int toolsGap = 8;
        int toolW = Math.max(1, (pw - 48 - toolsGap * 2) / 3);
        addTool(px + 16, toolsY + 22, toolW, "Проверка модов",
                () -> minecraft.gui.setScreen(new ModCheckScreen(this)));
        addTool(px + 16 + toolW + toolsGap, toolsY + 22, toolW, "Статистика",
                () -> minecraft.gui.setScreen(new StatisticsScreen(this)));
        addTool(px + 16 + (toolW + toolsGap) * 2, toolsY + 22, toolW, "Discord webhook",
                () -> minecraft.gui.setScreen(new DiscordWebhookScreen(this)));
        addTool(px + 16, toolsY + 50, toolW, "Дата вайпа",
                () -> minecraft.gui.setScreen(new WipeDateScreen(this)));

        addRenderableWidget(Button.builder(Component.literal("← На главную"),
                button -> NexiumTabs.open(this, NexiumTabs.HOME))
                .bounds(px + 16, py + ph - 30, pw - 32, 20).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xB8000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        graphics.text(font, "НАСТРОЙКИ", px + 18, py + 17, UiTheme.text(), false);
        graphics.text(font, "Параметры Nexium и быстрые инструменты", px + 18, py + 45,
                UiTheme.muted(), false);

        int cardY = py + 66;
        int cardH = 158;
        UiTheme.drawCard(graphics, leftX, cardY, colWidth, cardH, true);
        UiTheme.drawCard(graphics, rightX, cardY, colWidth, cardH, false);
        graphics.text(font, "ФУНКЦИИ", leftX + 10, cardY + 9, UiTheme.accent(), false);
        graphics.text(font, "ВНЕШНИЙ ВИД", rightX + 10, cardY + 9, UiTheme.accent(), false);

        int toolsY = py + 246;
        UiTheme.drawCard(graphics, px + 16, toolsY, pw - 32, 82, false);
        graphics.text(font, "ИНСТРУМЕНТЫ", px + 26, toolsY + 9, UiTheme.accent(), false);

        boolean enabled = ModSettings.isEnabled();
        String state = enabled ? "АКТИВЕН" : "ОТКЛЮЧЁН";
        int stateColor = enabled ? 0xFF55C98A : 0xFFE06B72;
        graphics.text(font, state, px + pw - 18 - font.width(state), py + 17, stateColor, false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
