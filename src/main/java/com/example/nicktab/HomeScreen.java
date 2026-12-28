package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class HomeScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelH;
    private int rowTop, rowHeight;
    private final List<Button> navButtons = new ArrayList<>();

    private static final int[] TABS = {
        NexiumTabs.RULES, NexiumTabs.JOURNAL, NexiumTabs.SCREENSHOTS,
        NexiumTabs.SETTINGS, NexiumTabs.RECORDINGS, NexiumTabs.AI_MODERATION
    };
    private static final String[] TITLES = {
        "Правила", "Журнал наказаний", "Скриншоты",
        "Настройки", "Записи экрана", "ИИ-модерация"
    };

    public HomeScreen(Screen parent) {
        super(Component.literal("Nexium"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        navButtons.clear();

        panelW = Math.min(188, Math.max(166, width / 5));
        rowHeight = 29;
        rowTop = 22;
        panelH = rowTop + (TABS.length - 1) * rowHeight + 24 + 3;
        panelY = Math.max(8, (height - panelH) / 2);
        panelX = width - panelW - 8;

        for (int i = 0; i < TABS.length; i++) {
            final int tab = TABS[i];
            int y = panelY + rowTop + i * rowHeight;
            Button button = Button.builder(Component.literal(TITLES[i]),
                    b -> NexiumTabs.open(this, tab))
                    .bounds(panelX + 7, y, panelW - 14, 24)
                    .build();
            navButtons.add(button);
            addRenderableWidget(button);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // The main menu opens and closes without a dimming overlay.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean shadow = !UiTheme.light();
        UiTheme.drawPanel(graphics, panelX, panelY, panelW, panelH);
        graphics.text(font, "NEXIUM", panelX + 12, panelY + (20 - font.lineHeight) / 2, UiTheme.accent(), shadow);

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
