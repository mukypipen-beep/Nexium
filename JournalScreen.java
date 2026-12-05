package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class JournalScreen extends Screen {
    private final Screen parent;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private boolean empty;

    public JournalScreen(Screen parent) {
        super(Component.literal("Nexium - Journal"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = ModSettings.panelWidth(width);
        ph = Math.min(height - 16, Math.max(300, ModSettings.panelHeight(height)));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();

        List<String> nicks = PunishLog.recent();
        empty = nicks.isEmpty();

        int cols = 5;
        int gap = 8;
        int bw = (pw - 32 - gap * (cols - 1)) / cols;

        for (int i = 0; i < nicks.size(); i++) {
            final String nick = nicks.get(i);
            int col = i % cols;
            int row = i / cols;

            addRenderableWidget(Button.builder(Component.literal(nick),
                    button -> minecraft.gui.setScreen(new PlayerDetailsScreen(this, nick, false)))
                    .bounds(px + 16 + col * (bw + gap), py + 76 + row * 22, bw, 18)
                    .build());
        }

        addRenderableWidget(Button.builder(Component.literal("Назад"),
                button -> NexiumTabs.open(this, NexiumTabs.RULES))
                .bounds(px + 16, py + ph - 30, 90, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Пример"),
                button -> minecraft.gui.setScreen(new PlayerDetailsScreen(this, "ExamplePlayer", true)))
                .bounds(px + (pw - 100) / 2, py + ph - 30, 100, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Очистить"), button -> {
            PunishLog.clear();
            rebuild();
        }).bounds(px + pw - 126, py + ph - 30, 110, 18).build());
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

        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        graphics.text(font, "/  Журнал наказаний",
                px + 18 + font.width("NEXIUM") + 6, py + 17, UiTheme.muted(), shadow);

        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        graphics.text(font, "Последние 30 игроков. Нажми на ник, чтобы открыть карточку.",
                px + 18, py + 49, UiTheme.muted(), shadow);

        if (empty) {
            graphics.text(font, "Пока пусто. Игроки появятся после команд наказаний.",
                    px + 18, py + 82, UiTheme.text(), shadow);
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