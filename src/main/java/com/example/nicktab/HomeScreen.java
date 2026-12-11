package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class HomeScreen extends Screen {
    private static final long ANIMATION_DURATION_NANOS = 320_000_000L;

    private final Screen parent;
    private int panelX, panelY, panelW, panelH;
    private int rowTop, rowHeight;
    private long animationStartedAt;
    private boolean closing;
    private int pendingTab = -1;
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
        rowTop = 22;
        panelH = rowTop + (TABS.length - 1) * rowHeight + 24 + 3;
        panelY = Math.max(8, (height - panelH) / 2);

        closing = false;
        pendingTab = -1;
        animationStartedAt = System.nanoTime();
        panelX = width + 8;

        for (int i = 0; i < TABS.length; i++) {
            final int tab = TABS[i];
            int y = panelY + rowTop + i * rowHeight;
            Button button = Button.builder(Component.literal(TITLES[i]),
                    b -> beginClose(tab))
                    .bounds(panelX + 7, y, panelW - 14, 24)
                    .build();
            navButtons.add(button);
            addRenderableWidget(button);
        }
    }

    private float animationProgress() {
        long elapsed = Math.max(0L, System.nanoTime() - animationStartedAt);
        return Math.min(1.0f, elapsed / (float) ANIMATION_DURATION_NANOS);
    }

    private void updatePanelPosition() {
        float t = animationProgress();
        float eased;
        int shownX = width - panelW - 8;
        int hiddenX = width + 8;

        if (closing) {
            // Ease into motion on exit, reversing the opening trajectory smoothly.
            eased = t * t * (3.0f - 2.0f * t);
            panelX = Math.round(shownX + (hiddenX - shownX) * eased);
        } else {
            // Smooth ease-out, evaluated every rendered frame rather than every tick.
            eased = 1.0f - (float) Math.pow(1.0f - t, 3.0f);
            panelX = Math.round(hiddenX + (shownX - hiddenX) * eased);
        }

        for (Button button : navButtons) {
            button.setX(panelX + 7);
        }
    }

    private void beginClose(int tab) {
        if (closing) return;
        closing = true;
        pendingTab = tab;
        animationStartedAt = System.nanoTime();
        updatePanelPosition();
    }

    @Override
    public void tick() {
        super.tick();
        updatePanelPosition();

        if (closing && animationProgress() >= 1.0f) {
            if (pendingTab >= 0) {
                NexiumTabs.open(this, pendingTab);
            } else {
                minecraft.gui.setScreen(parent);
            }
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,
                                boolean doubleClick) {
        if (closing) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally leave the game world untouched behind the navigation drawer.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updatePanelPosition();
        boolean shadow = !UiTheme.light();

        int right = panelX + panelW;
        int headerBottom = panelY + 16;
        int outline = UiTheme.blend(ModSettings.getFrameColor(),
                UiTheme.light() ? 0xFFD9E0EA : 0xFF344153, 0.78f);
        int header = UiTheme.light() ? 0xFFFFFFFF : 0xFF1B2634;
        int shadowColor = UiTheme.light() ? 0x16000000 : 0x52000000;

        graphics.fill(panelX - 5, panelY - 5, right + 5, panelY + panelH + 5, shadowColor);
        graphics.fill(panelX, panelY, right, headerBottom, header);
        graphics.fill(panelX, headerBottom, right, panelY + panelH, UiTheme.surface());

        graphics.fill(panelX, panelY, right, panelY + 1, outline);
        graphics.fill(panelX, panelY, panelX + 1, headerBottom, outline);
        graphics.fill(right - 1, panelY, right, headerBottom, outline);
        graphics.fill(panelX, headerBottom - 1, right, headerBottom, UiTheme.sep());
        graphics.fill(panelX, panelY, panelX + 3, headerBottom, UiTheme.accent());

        graphics.text(font, "NEXIUM", panelX + 12, panelY + 4, UiTheme.accent(), shadow);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        beginClose(-1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
