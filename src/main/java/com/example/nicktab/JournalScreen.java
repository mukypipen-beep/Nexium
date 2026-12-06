package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class JournalScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private static final int ROW_GAP = 4;

    private final Screen parent;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private int scrollOffset;
    private int listTop;
    private int listBottom;
    private int maxScroll;
    private boolean empty;

    public JournalScreen(Screen parent) {
        super(Component.literal("Nexium - Journal"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        List<String> nicks = PunishLog.recent();
        pw = Math.min(340, Math.max(280, width - 24));
        ph = Math.min(height - 16,
                Math.max(190, Math.min(420, 112 + Math.min(nicks.size(), 13) * (ROW_HEIGHT + ROW_GAP))));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        listTop = py + 64;
        listBottom = py + ph - 40;
        maxScroll = Math.max(0, nicks.size() * (ROW_HEIGHT + ROW_GAP) - (listBottom - listTop));
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
        rebuild();
    }

    private void rebuild() {
        clearWidgets();

        List<String> nicks = PunishLog.recent();
        empty = nicks.isEmpty();
        maxScroll = Math.max(0, nicks.size() * (ROW_HEIGHT + ROW_GAP) - (listBottom - listTop));
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        for (int i = 0; i < nicks.size(); i++) {
            int y = listTop + i * (ROW_HEIGHT + ROW_GAP) - scrollOffset;
            if (y < listTop || y + ROW_HEIGHT > listBottom) continue;

            String nick = nicks.get(i);
            addRenderableWidget(Button.builder(Component.empty(),
                    button -> minecraft.gui.setScreen(new PlayerDetailsScreen(this, nick, false)))
                    .bounds(px + 14, y, pw - 28, ROW_HEIGHT)
                    .build());
        }

        addRenderableWidget(Button.builder(Component.literal("На главную"),
                button -> NexiumTabs.open(this, NexiumTabs.HOME))
                .bounds(px + 14, py + ph - 28, 96, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Очистить"), button -> {
            PunishLog.clear();
            scrollOffset = 0;
            rebuild();
        }).bounds(px + pw - 104, py + ph - 28, 90, 18).build());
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

        graphics.text(font, "NEXIUM", px + 16, py + 13, UiTheme.accent(), shadow);
        graphics.text(font, "/ Журнал", px + 16 + font.width("NEXIUM") + 6,
                py + 13, UiTheme.muted(), shadow);
        graphics.fill(px + 10, py + 34, px + pw - 10, py + 35, UiTheme.sep());

        graphics.text(font, "Игроки: " + PunishLog.recent().size(),
                px + 15, py + 44, UiTheme.muted(), shadow);
        UiTheme.drawCard(graphics, px + 12, listTop - 3, pw - 24, listBottom - listTop + 3, false);

        if (empty) {
            graphics.text(font, "История пока пуста",
                    px + 22, listTop + 8, UiTheme.muted(), shadow);
        }

        if (maxScroll > 0) {
            int barX = px + pw - 8;
            int viewport = listBottom - listTop;
            int content = PunishLog.recent().size() * (ROW_HEIGHT + ROW_GAP);
            int thumbHeight = Math.max(18, viewport * viewport / Math.max(viewport, content));
            int thumbY = listTop + (viewport - thumbHeight) * scrollOffset / maxScroll;
            graphics.fill(barX, listTop, barX + 2, listBottom, 0x553B4657);
            graphics.fill(barX, thumbY, barX + 2, thumbY + thumbHeight, ModSettings.accentA());
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // Draw journal nicknames separately at a slightly larger scale than standard button text.
        final float nickScale = 1.15f;
        graphics.pose().pushMatrix();
        graphics.pose().scale(nickScale, nickScale);
        List<String> visibleNicks = PunishLog.recent();
        for (int i = 0; i < visibleNicks.size(); i++) {
            int rowY = listTop + i * (ROW_HEIGHT + ROW_GAP) - scrollOffset;
            if (rowY < listTop || rowY + ROW_HEIGHT > listBottom) continue;
            String nick = visibleNicks.get(i);
            float drawX = (px + pw / 2.0f) / nickScale - font.width(nick) / 2.0f;
            float drawY = (rowY + (ROW_HEIGHT - font.lineHeight * nickScale) / 2.0f) / nickScale;
            graphics.text(font, nick, (int) drawX, (int) drawY, 0xFFFFFFFF, !UiTheme.light());
        }
        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= px + 8 && mouseX <= px + pw - 8
                && mouseY >= listTop && mouseY <= listBottom && maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll,
                    scrollOffset - (int) Math.signum(verticalAmount) * 42));
            rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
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
