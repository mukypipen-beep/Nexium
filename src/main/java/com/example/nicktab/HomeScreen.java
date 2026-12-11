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
    private int animationTicks;
    private final List<Button> navButtons = new ArrayList<>();

    private static final int[] TABS = {
        NexiumTabs.RULES, NexiumTabs.JOURNAL, NexiumTabs.SCREENSHOTS,
        NexiumTabs.SETTINGS, NexiumTabs.RECORDINGS
    };
    private static final String[] TITLES = {
        "Правила", "Журнал наказаний", "Скриншоты",
        "Настройки", "Записи экрана"
    };

    public HomeScreen(Screen parent) {
        super(Component.literal("Nexium"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        navButtons.clear();

        panelW = Math.min(184, Math.max(166, width / 5));
        rowHeight = 36;
        rowTop = 42;
        panelH = rowTop + TABS.length * rowHeight + 10;
        panelY = Math.max(8, (height - panelH) / 2);

        // Start just outside the left edge; tick() eases the drawer into view.
        panelX = width + 8;
        animationTicks = 0;

        for (int i = 0; i < TABS.length; i++) {
            final int tab = TABS[i];
            int y = panelY + rowTop + i * rowHeight;
            Button button = Button.builder(Component.literal(TITLES[i]),
                    b -> NexiumTabs.open(this, tab))
                    .bounds(panelX + 8, y, panelW - 16, 29)
                    .build();
            navButtons.add(button);
            addRenderableWidget(button);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (animationTicks < 12) animationTicks++;
        float t = Math.min(1.0f, animationTicks / 12.0f);
        float eased = 1.0f - (float) Math.pow(1.0f - t, 3.0f);
        panelX = Math.round((width + 8) + ((width - panelW - 8) - (width + 8)) * eased);
        for (Button button : navButtons) {
            button.setX(panelX + 8);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally leave the game world untouched behind the navigation drawer.
    }

    private void drawSectionIcon(GuiGraphicsExtractor g, int type, int x, int y, int color) {
        int ink = UiTheme.surfaceCard();
        int hi = UiTheme.text();
        switch (type) {
            case 0 -> {
                g.fill(x + 3, y + 1, x + 15, y + 18, color);
                g.fill(x + 11, y + 1, x + 15, y + 5, UiTheme.sep());
                g.fill(x + 6, y + 6, x + 12, y + 7, ink);
                g.fill(x + 6, y + 9, x + 13, y + 10, ink);
                g.fill(x + 6, y + 12, x + 11, y + 13, ink);
                g.fill(x + 6, y + 15, x + 10, y + 16, ink);
                g.fill(x + 2, y + 4, x + 3, y + 17, hi);
            }
            case 1 -> {
                g.fill(x + 1, y + 4, x + 9, y + 17, color);
                g.fill(x + 9, y + 4, x + 17, y + 17, color);
                g.fill(x + 8, y + 4, x + 10, y + 18, hi);
                g.fill(x + 3, y + 7, x + 7, y + 8, ink);
                g.fill(x + 3, y + 10, x + 7, y + 11, ink);
                g.fill(x + 11, y + 7, x + 15, y + 8, ink);
                g.fill(x + 11, y + 10, x + 15, y + 11, ink);
                g.fill(x + 3, y + 14, x + 7, y + 15, ink);
                g.fill(x + 11, y + 14, x + 15, y + 15, ink);
                g.fill(x + 2, y + 2, x + 7, y + 4, hi);
                g.fill(x + 11, y + 2, x + 16, y + 4, hi);
            }
            case 2 -> {
                g.fill(x + 1, y + 2, x + 18, y + 17, color);
                g.fill(x + 3, y + 4, x + 16, y + 15, ink);
                g.fill(x + 12, y + 5, x + 15, y + 8, hi);
                g.fill(x + 4, y + 12, x + 8, y + 8, color);
                g.fill(x + 7, y + 12, x + 11, y + 9, color);
                g.fill(x + 10, y + 12, x + 15, y + 7, color);
                g.fill(x + 3, y + 14, x + 16, y + 15, hi);
                g.fill(x + 5, y + 1, x + 14, y + 2, hi);
            }
            case 3 -> {
                g.fill(x + 2, y + 4, x + 18, y + 6, color);
                g.fill(x + 2, y + 9, x + 18, y + 11, color);
                g.fill(x + 2, y + 14, x + 18, y + 16, color);
                g.fill(x + 6, y + 2, x + 9, y + 8, hi);
                g.fill(x + 13, y + 7, x + 16, y + 13, hi);
                g.fill(x + 4, y + 12, x + 7, y + 18, hi);
                g.fill(x + 7, y + 4, x + 8, y + 6, ink);
                g.fill(x + 14, y + 9, x + 15, y + 11, ink);
                g.fill(x + 5, y + 14, x + 6, y + 16, ink);
            }
            default -> {
                g.fill(x + 1, y + 5, x + 12, y + 16, color);
                g.fill(x + 12, y + 7, x + 18, y + 14, color);
                g.fill(x + 4, y + 2, x + 9, y + 5, hi);
                g.fill(x + 4, y + 8, x + 9, y + 13, ink);
                g.fill(x + 6, y + 9, x + 8, y + 12, hi);
                g.fill(x + 15, y + 9, x + 17, y + 11, hi);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean shadow = !UiTheme.light();

        // Compact right-side drawer; the game world remains visible behind it.
        UiTheme.drawPanel(graphics, panelX, panelY, panelW, panelH);
        graphics.text(font, "NEXIUM", panelX + 16, panelY + 13, UiTheme.accent(), shadow);
        graphics.fill(panelX + 10, panelY + 29, panelX + panelW - 10, panelY + 30, UiTheme.sep());

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < TABS.length; i++) {
            int y = panelY + rowTop + i * rowHeight;
            drawSectionIcon(graphics, i, panelX + 16, y + 6, UiTheme.accent());
        }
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
