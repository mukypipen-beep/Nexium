package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private final Screen parent;
    private int px, py, pw, ph;
    private int leftX, rightX, colWidth;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(520, Math.max(1, width - 24));
        ph = Math.min(350, Math.max(1, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        leftX = px + 12;
        rightX = px + pw / 2 + 4;
        colWidth = Math.max(1, (pw - 32) / 2);
        rebuild();
    }

    private static String onOff(boolean value) { return value ? "ВКЛ" : "ВЫКЛ"; }

    private void addToggle(int x, int y, int w, String label, Runnable action) {
        int safeW = Math.max(1, Math.min(w, px + pw - 12 - x));
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(x, y, safeW, 18).build());
    }

    private void addTool(int x, int y, int w, String label, Runnable action) {
        int safeW = Math.max(1, Math.min(w, px + pw - 12 - x));
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(x, y, safeW, 18).build());
    }

    private void rebuild() {
        clearWidgets();
        int inset = 10;
        int featureY = py + 88;
        int controlW = colWidth - inset * 2;

        addToggle(leftX + inset, featureY, controlW,
                "ENG в чате · " + onOff(ModSettings.isEnglishOnChat()),
                () -> ModSettings.setEnglishOnChat(!ModSettings.isEnglishOnChat()));
        addToggle(leftX + inset, featureY + 20, controlW,
                "Доказательства: сервер · " + onOff(ModSettings.isEvidenceServerEnabled()),
                () -> ModSettings.setEvidenceServerEnabled(!ModSettings.isEvidenceServerEnabled()));
        addToggle(leftX + inset, featureY + 40, controlW,
                "Доказательства: одиночка · " + onOff(ModSettings.isEvidenceSingleplayerEnabled()),
                () -> ModSettings.setEvidenceSingleplayerEnabled(!ModSettings.isEvidenceSingleplayerEnabled()));
        addToggle(leftX + inset, featureY + 60, controlW,
                "Подсказки наказаний · " + onOff(ModSettings.isPunishmentHoverEnabled()),
                () -> ModSettings.setPunishmentHoverEnabled(!ModSettings.isPunishmentHoverEnabled()));
        addToggle(leftX + inset, featureY + 80, controlW,
                "Правила нарушений в чате · " + onOff(ModSettings.isChatRuleTooltipEnabled()),
                () -> ModSettings.setChatRuleTooltipEnabled(!ModSettings.isChatRuleTooltipEnabled()));
        addToggle(leftX + inset, featureY + 100, controlW,
                "Инфо над игроками · " + onOff(ModSettings.isPlayerInfoAboveNameEnabled()),
                () -> ModSettings.setPlayerInfoAboveNameEnabled(!ModSettings.isPlayerInfoAboveNameEnabled()));

        int appearanceY = py + 94;
        addToggle(rightX + inset, appearanceY, controlW,
                "Тема · " + (RulesScreen.lightTheme ? "Светлая" : "Тёмная"), () -> {
                    RulesScreen.lightTheme = !RulesScreen.lightTheme;
                    ModSettings.setLightTheme(RulesScreen.lightTheme);
                });
        addToggle(rightX + inset, appearanceY + 22, controlW,
                "Акцент · " + ModSettings.accentName(),
                () -> ModSettings.setAccent(ModSettings.getAccent() + 1));
        addToggle(rightX + inset, appearanceY + 44, controlW,
                "Фон рамки · " + ModSettings.panelBackgroundName(),
                () -> ModSettings.setPanelBackground(ModSettings.panelBackgroundIndex() + 1));
        addTool(rightX + inset, appearanceY + 66, controlW,
                "Настроить предметы", () -> minecraft.gui.setScreen(new DroppedItemsSettingsScreen(this)));

        int toolsY = py + 216;
        int innerX = px + 20;
        int innerW = Math.max(1, pw - 40);
        int toolGap = 8;
        int toolW = Math.max(1, (innerW - toolGap * 2) / 3);
        int x1 = innerX;
        int x2 = innerX + toolW + toolGap;
        int x3 = innerX + (toolW + toolGap) * 2;

        addTool(x1, toolsY + 20, toolW, "Проверка модов",
                () -> minecraft.gui.setScreen(new ModCheckScreen(this)));
        addTool(x2, toolsY + 20, toolW, "Статистика",
                () -> minecraft.gui.setScreen(new StatisticsScreen(this)));
        addTool(x3, toolsY + 20, toolW, "Discord",
                () -> minecraft.gui.setScreen(new DiscordWebhookScreen(this)));
        addTool(x1, toolsY + 43, toolW, "Дата вайпа",
                () -> minecraft.gui.setScreen(new WipeDateScreen(this)));

        addRenderableWidget(Button.builder(Component.literal("← На главную"),
                button -> NexiumTabs.open(this, NexiumTabs.HOME))
                .bounds(px + 12, py + ph - 26, pw - 24, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "НАСТРОЙКИ", px + 14, py + (20 - font.lineHeight) / 2, UiTheme.text(), shadow);
        graphics.text(font, "Функции и параметры интерфейса", px + 14, py + 31, UiTheme.muted(), shadow);

        int cardY = py + 54;
        int cardH = 154;
        UiTheme.drawCard(graphics, leftX, cardY, colWidth, cardH, true);
        UiTheme.drawCard(graphics, rightX, cardY, colWidth, cardH, false);
        graphics.text(font, "ФУНКЦИИ", leftX + 8, cardY + 8, UiTheme.accent(), shadow);
        graphics.text(font, "ВНЕШНИЙ ВИД", rightX + 8, cardY + 8, UiTheme.accent(), shadow);

        int toolsY = py + 216;
        UiTheme.drawCard(graphics, px + 12, toolsY, pw - 24, 70, false);
        graphics.text(font, "ДОПОЛНИТЕЛЬНО", px + 20, toolsY + 7, UiTheme.accent(), shadow);

        String state = ModSettings.isEnabled() ? "АКТИВЕН" : "ОТКЛЮЧЁН";
        graphics.text(font, state, px + pw - 14 - font.width(state), py + (20 - font.lineHeight) / 2,
                ModSettings.isEnabled() ? 0xFF55C98A : 0xFFE06B72, shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}