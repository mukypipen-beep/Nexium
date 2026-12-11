package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HomeScreen extends Screen {
    private final Screen parent;
    private int railWidth;
    private int contentX;
    private int contentWidth;
    private int cardTop;
    private int cardWidth;
    private int cardHeight;
    private int columns;
    private int gap;

    private static final int[] TABS = {
        NexiumTabs.RULES, NexiumTabs.JOURNAL, NexiumTabs.SCREENSHOTS,
        NexiumTabs.MODS, NexiumTabs.SETTINGS, NexiumTabs.RECORDINGS
    };
    private static final String[] TITLES = {
        "Правила сервера", "Журнал наказаний", "Скриншоты",
        "Проверка модов", "Настройки", "Записи экрана"
    };
    private static final String[] DESCRIPTIONS = {
        "Поиск по правилам и быстрый доступ к пунктам",
        "История наказаний и поиск игроков",
        "Просмотр, сортировка и обработка доказательств",
        "Инструменты проверки клиентских модификаций",
        "Параметры интерфейса и функции Nexium",
        "Запись игрового процесса и просмотр видео"
    };
    private static final String[] ICONS = {"Р", "Ж", "С", "М", "Н", "В"};

    public HomeScreen(Screen parent) {
        super(Component.literal("Nexium"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        railWidth = 56;
        contentX = railWidth + 24;
        contentWidth = Math.max(1, width - contentX - 24);
        gap = 12;
        columns = contentWidth >= 500 ? 2 : 1;
        cardWidth = Math.max(1, (contentWidth - gap * (columns - 1)) / columns);
        cardTop = 92;
        int availableHeight = Math.max(72, height - cardTop - 34);
        cardHeight = Math.max(72, Math.min(108, (availableHeight - gap * 2) / 3));

        for (int i = 0; i < TABS.length; i++) {
            final int tab = TABS[i];
            int row = i / columns;
            int col = i % columns;
            int x = contentX + col * (cardWidth + gap);
            int y = cardTop + row * (cardHeight + gap);
            addRenderableWidget(Button.builder(Component.literal("Открыть раздел"),
                    b -> NexiumTabs.open(this, tab))
                    .bounds(x + 12, y + cardHeight - 27, cardWidth - 24, 20).build());

            addRenderableWidget(Button.builder(Component.literal(ICONS[i]),
                    b -> NexiumTabs.open(this, tab))
                    .bounds(13, 76 + i * 43, 30, 30).build());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, UiTheme.surface());
        graphics.fill(0, 0, railWidth, height, UiTheme.surfaceRaised());
        UiTheme.drawDivider(graphics, railWidth - 1, 0, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean shadow = false;
        graphics.text(font, "NEXIUM", contentX, 24, UiTheme.accent(), shadow);
        graphics.text(font, "Рабочее пространство", contentX, 46, UiTheme.text(), shadow);
        graphics.text(font, "Выберите инструмент для работы", contentX, 64, UiTheme.muted(), shadow);

        graphics.text(font, "N", 19, 24, UiTheme.accent(), shadow);
        graphics.text(font, "NEXIUM", 10, 49, UiTheme.muted(), shadow);
        UiTheme.drawDivider(graphics, 12, 65, railWidth - 24);

        for (int i = 0; i < TABS.length; i++) {
            int row = i / columns;
            int col = i % columns;
            int x = contentX + col * (cardWidth + gap);
            int y = cardTop + row * (cardHeight + gap);
            UiTheme.drawCard(graphics, x, y, cardWidth, cardHeight, false);
            graphics.fill(x + 12, y + 12, x + 36, y + 36, UiTheme.surface());
            graphics.text(font, ICONS[i], x + 20 - font.width(ICONS[i]) / 2,
                    y + 19, UiTheme.accent(), shadow);
            graphics.text(font, TITLES[i], x + 44, y + 13, UiTheme.text(), shadow);
            String description = DESCRIPTIONS[i];
            int maxDescriptionWidth = Math.max(30, cardWidth - 58);
            while (font.width(description) > maxDescriptionWidth && description.length() > 4) {
                description = description.substring(0, description.length() - 4) + "…";
            }
            graphics.text(font, description, x + 44, y + 30, UiTheme.muted(), shadow);
        }

        String footer = "MODERATION WORKSPACE";
        graphics.text(font, footer, contentX, height - 18, UiTheme.muted(), shadow);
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
