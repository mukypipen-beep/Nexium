package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HomeScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelH;
    private int cardX, cardY, cardW, cardH, gap, columns;

    private static final int[] TABS = {
        NexiumTabs.RULES, NexiumTabs.JOURNAL, NexiumTabs.SCREENSHOTS,
        NexiumTabs.MODS, NexiumTabs.SETTINGS, NexiumTabs.RECORDINGS
    };
    private static final String[] TITLES = {
        "Правила сервера", "Журнал наказаний", "Скриншоты",
        "Проверка модов", "Настройки", "Записи экрана"
    };
    private static final String[] DESCRIPTIONS = {
        "Поиск и разделы правил", "История наказаний игроков",
        "Просмотр и обработка доказательств", "Сканирование клиентских модов",
        "Параметры и инструменты Nexium", "Запись и просмотр видео"
    };
    private static final String[] ICONS = {"Р", "Ж", "С", "М", "Н", "В"};

    public HomeScreen(Screen parent) {
        super(Component.literal("Nexium"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        panelW = Math.min(520, Math.max(1, width - 24));
        panelH = Math.min(340, Math.max(1, height - 20));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        gap = 8;
        columns = panelW >= 400 ? 2 : 1;
        cardW = Math.max(1, (panelW - 36 - gap * (columns - 1)) / columns);
        cardH = Math.min(72, Math.max(48, (panelH - 116 - gap * 2) / 3));
        cardX = panelX + 14;
        cardY = panelY + 62;

        for (int i = 0; i < TABS.length; i++) {
            final int tab = TABS[i];
            int row = i / columns;
            int col = i % columns;
            int x = cardX + col * (cardW + gap);
            int y = cardY + row * (cardH + gap);
            addRenderableWidget(Button.builder(Component.literal("Открыть  →"),
                    b -> NexiumTabs.open(this, tab))
                    .bounds(x + 10, y + cardH - 23, cardW - 20, 18).build());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, UiTheme.surface());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, panelX, panelY, panelW, panelH);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", panelX + 16, panelY + 15, UiTheme.accent(), shadow);
        graphics.text(font, "Рабочая панель модератора", panelX + 16, panelY + 32, UiTheme.muted(), shadow);

        for (int i = 0; i < TABS.length; i++) {
            int row = i / columns;
            int col = i % columns;
            int x = cardX + col * (cardW + gap);
            int y = cardY + row * (cardH + gap);
            boolean unchanged = TABS[i] == NexiumTabs.RULES
                    || TABS[i] == NexiumTabs.SCREENSHOTS
                    || TABS[i] == NexiumTabs.RECORDINGS;
            UiTheme.drawCard(graphics, x, y, cardW, cardH, false);
            graphics.fill(x + 9, y + 9, x + 31, y + 31, UiTheme.surfaceRaised());
            graphics.text(font, ICONS[i], x + 20 - font.width(ICONS[i]) / 2,
                    y + 16, UiTheme.accent(), shadow);
            graphics.text(font, TITLES[i], x + 38, y + 9, UiTheme.text(), shadow);
            graphics.text(font, DESCRIPTIONS[i], x + 38, y + 25, UiTheme.muted(), shadow);
        }
        String footer = "NEXIUM  •  MODERATION TOOLS";
        graphics.text(font, footer, panelX + (panelW - font.width(footer)) / 2,
                panelY + panelH - 17, UiTheme.muted(), shadow);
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
