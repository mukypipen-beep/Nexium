package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private static final String[] RANKS = {"moder", "helper", "admin", "curator"};
    private static final String[] ACCENT_NAMES = {"\u0417\u043E\u043B\u043E\u0442\u043E", "\u0421\u0438\u043D\u0438\u0439", "\u0417\u0435\u043B\u0451\u043D\u044B\u0439", "\u041A\u0440\u0430\u0441\u043D\u044B\u0439", "\u0420\u043E\u0437\u043E\u0432\u044B\u0439"};
    private static final String[] SIZE_NAMES = {"\u043C\u0430\u043B\u043E\u0435", "\u0441\u0440\u0435\u0434\u043D\u0435\u0435", "\u0431\u043E\u043B\u044C\u0448\u043E\u0435"};

    private final Screen parent;
    private int px;
    private int py;
    private int pw;
    private final int ph = 218;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Nexium - Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.max(460, Math.min(ModSettings.panelWidth(width), 560));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rebuild();
    }

    private static String onOff(boolean value) {
        return value ? "\u0432\u043A\u043B" : "\u0432\u044B\u043A\u043B";
    }

    private void toggle(int index, String label, Runnable action) {
        int gap = 14;
        int bw = (pw - 32 - gap) / 2;
        int col = index % 2;
        int row = index / 2;
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            rebuild();
        }).bounds(px + 16 + col * (bw + gap), py + 66 + row * 28, bw, 20).build());
    }

    private void rebuild() {
        clearWidgets();
        toggle(0, "ENG \u0432 \u0447\u0430\u0442\u0435: " + onOff(ModSettings.isEnglishOnChat()),
            () -> ModSettings.setEnglishOnChat(!ModSettings.isEnglishOnChat()));
        toggle(1, "\u0414\u043E\u043A\u0430\u0437\u0430\u0442\u0435\u043B\u044C\u0441\u0442\u0432\u0430: " + onOff(ModSettings.isEvidenceEnabled()),
            () -> ModSettings.setEvidenceEnabled(!ModSettings.isEvidenceEnabled()));
        toggle(2, "\u0422\u0435\u043C\u0430: " + (RulesScreen.lightTheme ? "\u0441\u0432\u0435\u0442\u043B\u0430\u044F" : "\u0442\u0451\u043C\u043D\u0430\u044F"), () -> {
            RulesScreen.lightTheme = !RulesScreen.lightTheme;
            ModSettings.setLightTheme(RulesScreen.lightTheme);
        });
        toggle(3, "\u0420\u0430\u0437\u043C\u0435\u0440 \u043E\u043A\u043D\u0430: " + SIZE_NAMES[ModSettings.getWindowSize()],
            () -> ModSettings.setWindowSize(ModSettings.getWindowSize() + 1));
        toggle(4, "\u0426\u0432\u0435\u0442: " + ACCENT_NAMES[ModSettings.getAccent()],
            () -> ModSettings.setAccent(ModSettings.getAccent() + 1));
        toggle(5, "\u0420\u0430\u043D\u0433 \u0432 \u0434\u043E\u043A\u0430\u0437\u0430\u0442\u0435\u043B\u044C\u0441\u0442\u0432\u0430\u0445: " + ModSettings.getModerRank(), () -> {
            int next = 0;
            for (int i = 0; i < RANKS.length; i++) {
                if (RANKS[i].equalsIgnoreCase(ModSettings.getModerRank())) {
                    next = (i + 1) % RANKS.length;
                    break;
                }
            }
            ModSettings.setModerRank(RANKS[next]);
        });
        toggle(6, "\u041D\u0430\u0437\u0430\u0434", () -> NexiumTabs.open(this, NexiumTabs.RULES));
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
        graphics.text(font, "/  \u041D\u0430\u0441\u0442\u0440\u043E\u0439\u043A\u0438", px + 18 + font.width("NEXIUM") + 6, py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());
        boolean modEnabled = ModSettings.isEnabled();
        graphics.text(font,
            "\u041C\u043E\u0434: " + (modEnabled
                ? "\u0412\u043A\u043B\u044E\u0447\u0451\u043D"
                : "\u0412\u044B\u043A\u043B\u044E\u0447\u0435\u043D"),
            px + 18, py + 47,
            modEnabled ? 0xFF55DD77 : 0xFFFF5555, shadow);
        graphics.text(font, "\u0424\u0430\u0439\u043B: config/nicktab-settings.properties", px + 18, py + ph - 18, UiTheme.muted(), shadow);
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