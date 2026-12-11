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

        panelW = Math.min(172, Math.max(158, width / 5));
        rowHeight = 29;
        rowTop = 30;
        panelH = rowTop + (TABS.length - 1) * rowHeight + 24 + 5;
        panelY = Math.max(8, (height - panelH) / 2);

        // Start just outside the left edge; tick() eases the drawer into view.
        panelX = width + 8;
        animationTicks = 0;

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


    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean shadow = !UiTheme.light();

        // Keep the framed header, but use the same flat surface as the other workspaces below it.
        int right = panelX + panelW;
        int headerBottom = panelY + 22;
        int outline = UiTheme.blend(ModSettings.getFrameColor(),
                UiTheme.light() ? 0xFFD9E0EA : 0xFF344153, 0.78f);
        int header = UiTheme.light() ? 0xFFFFFFFF : 0xFF1B2634;
        int shadowColor = UiTheme.light() ? 0x16000000 : 0x52000000;

        graphics.fill(panelX - 5, panelY - 5, right + 5, panelY + panelH + 5, shadowColor);
        graphics.fill(panelX, panelY, right, headerBottom, header);
        graphics.fill(panelX, headerBottom, right, panelY + panelH, UiTheme.surface());

        // Frame only the title strip; no side or bottom frame around the buttons.
        graphics.fill(panelX, panelY, right, panelY + 1, outline);
        graphics.fill(panelX, panelY, panelX + 1, headerBottom, outline);
        graphics.fill(right - 1, panelY, right, headerBottom, outline);
        graphics.fill(panelX, headerBottom - 1, right, headerBottom, UiTheme.sep());
        graphics.fill(panelX, panelY, panelX + 3, headerBottom, UiTheme.accent());

        graphics.text(font, "NEXIUM", panelX + 12, panelY + 8, UiTheme.accent(), shadow);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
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
