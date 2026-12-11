package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HomeScreen extends Screen {
    private final Screen parent;
    private int menuX, menuW, panelX, panelY, panelW, panelH;
    private int rowTop, rowHeight;

    private static final int[] TABS = {
        NexiumTabs.RULES, NexiumTabs.JOURNAL, NexiumTabs.SCREENSHOTS,
        NexiumTabs.MODS, NexiumTabs.SETTINGS, NexiumTabs.RECORDINGS
    };
    private static final String[] TITLES = {
        "Правила", "Журнал наказаний", "Скриншоты",
        "Проверка модов", "Настройки", "Записи экрана"
    };

    public HomeScreen(Screen parent) {
        super(Component.literal("Nexium"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        menuW = Math.min(190, Math.max(142, width / 4));
        menuX = width - menuW;
        rowTop = 54;
        rowHeight = Math.max(30, Math.min(38, (height - 78) / TABS.length));

        int contentRight = Math.max(110, menuX - 18);
        panelW = Math.min(440, Math.max(110, contentRight - 24));
        panelH = Math.min(190, Math.max(110, height - 24));
        panelX = Math.max(8, (contentRight - panelW) / 2);
        panelY = (height - panelH) / 2;

        int buttonW = Math.max(1, menuW - 16);
        for (int i = 0; i < TABS.length; i++) {
            final int tab = TABS[i];
            int y = rowTop + i * rowHeight;
            if (y + rowHeight - 2 > height - 8) break;
            addRenderableWidget(Button.builder(Component.literal(TITLES[i]),
                    b -> NexiumTabs.open(this, tab))
                    .bounds(menuX + 8, y, buttonW, Math.min(30, rowHeight - 3)).build());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, UiTheme.surface());
    }

    private void drawSectionIcon(GuiGraphicsExtractor g, int type, int x, int y, int color) {
        // Each icon is drawn from simple shapes so it works with Minecraft's built-in font.
        switch (type) {
            case 0 -> { // rules: document
                g.fill(x + 3, y + 1, x + 14, y + 16, color);
                g.fill(x + 6, y + 5, x + 12, y + 6, UiTheme.surfaceCard());
                g.fill(x + 6, y + 8, x + 12, y + 9, UiTheme.surfaceCard());
                g.fill(x + 6, y + 11, x + 11, y + 12, UiTheme.surfaceCard());
            }
            case 1 -> { // journal: open book
                g.fill(x + 1, y + 3, x + 8, y + 15, color);
                g.fill(x + 9, y + 3, x + 16, y + 15, color);
                g.fill(x + 8, y + 3, x + 9, y + 15, UiTheme.surfaceCard());
                g.fill(x + 3, y + 6, x + 7, y + 7, UiTheme.surfaceCard());
                g.fill(x + 10, y + 6, x + 14, y + 7, UiTheme.surfaceCard());
            }
            case 2 -> { // screenshots: picture
                g.fill(x + 1, y + 2, x + 16, y + 14, color);
                g.fill(x + 3, y + 4, x + 14, y + 12, UiTheme.surfaceCard());
                g.fill(x + 4, y + 9, x + 8, y + 12, color);
                g.fill(x + 8, y + 7, x + 13, y + 12, color);
                g.fill(x + 11, y + 5, x + 13, y + 7, color);
            }
            case 3 -> { // mods: four connected blocks
                g.fill(x + 2, y + 2, x + 8, y + 8, color);
                g.fill(x + 10, y + 2, x + 16, y + 8, color);
                g.fill(x + 2, y + 10, x + 8, y + 16, color);
                g.fill(x + 10, y + 10, x + 16, y + 16, color);
                g.fill(x + 7, y + 7, x + 11, y + 11, UiTheme.surfaceCard());
            }
            case 4 -> { // settings: sliders
                g.fill(x + 2, y + 4, x + 16, y + 6, color);
                g.fill(x + 2, y + 9, x + 16, y + 11, color);
                g.fill(x + 2, y + 14, x + 16, y + 16, color);
                g.fill(x + 5, y + 2, x + 8, y + 8, color);
                g.fill(x + 11, y + 7, x + 14, y + 13, color);
            }
            default -> { // recordings: video camera
                g.fill(x + 1, y + 4, x + 11, y + 13, color);
                g.fill(x + 11, y + 6, x + 17, y + 11, color);
                g.fill(x + 4, y + 6, x + 8, y + 11, UiTheme.surfaceCard());
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean shadow = !UiTheme.light();
        UiTheme.drawPanel(graphics, panelX, panelY, panelW, panelH);
        graphics.text(font, "NEXIUM", panelX + 16, panelY + 20, UiTheme.accent(), shadow);
        graphics.text(font, "Рабочая панель модератора", panelX + 16, panelY + 39,
                UiTheme.text(), shadow);
        graphics.text(font, "Выберите нужный раздел в меню справа",
                panelX + 16, panelY + 61, UiTheme.muted(), shadow);

        graphics.fill(menuX, 0, width, height, UiTheme.surfaceRaised());
        graphics.fill(menuX, 0, menuX + 1, height, UiTheme.sep());
        graphics.text(font, "РАЗДЕЛЫ", menuX + 12, 20, UiTheme.accent(), shadow);
        graphics.fill(menuX + 10, 39, width - 10, 40, UiTheme.sep());

        for (int i = 0; i < TABS.length; i++) {
            int y = rowTop + i * rowHeight;
            if (y + rowHeight > height - 4) break;
            drawSectionIcon(graphics, i, menuX + 16, y + 5, UiTheme.accent());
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