package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class ModCheckScreen extends Screen {
    private static final int CATEGORY_A_COLOR = 0xFFFF5C8A;
    private static final int CATEGORY_B_COLOR = 0xFFFFB347;

    private final Screen parent;
    private List<ModScanner.Hit> hits = List.of();
    private int px;
    private int py;
    private int pw;
    private int ph;

    public ModCheckScreen(Screen parent) {
        super(Component.literal("Nexium - Mod check"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // Keep the mod-check window compact instead of reusing the large rules/settings panel size.
        pw = Math.min(360, Math.max(280, width - 24));
        ph = Math.min(240, Math.max(210, height - 24));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        hits = ModScanner.scan();
        clearWidgets();
        addRenderableWidget(Button.builder(Component.literal("\u041D\u0430\u0437\u0430\u0434"), button -> minecraft.gui.setScreen(parent))
            .bounds(px + 12, py + ph - 28, 72, 18).build());
        addRenderableWidget(Button.builder(Component.literal("\u041F\u0440\u043E\u0432\u0435\u0440\u0438\u0442\u044C \u0437\u0430\u043D\u043E\u0432\u043E"), button -> {
            hits = ModScanner.scan();
        }).bounds(px + pw - 12 - 122, py + ph - 28, 122, 18).build());
    }

    private String fit(String value, int maxWidth) {
        if (font.width(value) <= maxWidth) return value;
        String suffix = "...";
        int end = value.length();
        while (end > 0 && font.width(value.substring(0, end) + suffix) > maxWidth) end--;
        return value.substring(0, end) + suffix;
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
        graphics.text(font, "/  \u041F\u0440\u043E\u0432\u0435\u0440\u043A\u0430 \u043C\u043E\u0434\u043E\u0432", px + 18 + font.width("NEXIUM") + 6, py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());
        graphics.text(font, "\u041F\u0440\u043E\u0432\u0435\u0440\u044F\u044E\u0442\u0441\u044F \u0442\u043E\u043B\u044C\u043A\u043E \u043D\u0430\u0437\u0432\u0430\u043D\u0438\u044F \u043C\u043E\u0434\u043E\u0432 \u043D\u0430 \u044D\u0442\u043E\u043C \u043A\u043E\u043C\u043F\u044C\u044E\u0442\u0435\u0440\u0435. \u041D\u0438\u0447\u0435\u0433\u043E \u043D\u0435 \u043E\u0442\u043F\u0440\u0430\u0432\u043B\u044F\u0435\u0442\u0441\u044F.",
            px + 18, py + 48, UiTheme.muted(), shadow);

        int y = py + 66;
        int maxRows = Math.max(1, (ph - 66 - 36) / 14 - 1);
        if (hits.isEmpty()) {
            graphics.text(font, "\u0417\u0430\u043F\u0440\u0435\u0449\u0451\u043D\u043D\u044B\u0445 \u043C\u043E\u0434\u043E\u0432 \u043D\u0435 \u043D\u0430\u0439\u0434\u0435\u043D\u043E.", px + 18, y, shadow ? 0xFF76D7A7 : 0xFF2E7D5B, shadow);
        } else {
            graphics.text(font, "\u041D\u0430\u0439\u0434\u0435\u043D\u043E: " + hits.size(), px + 18, y, UiTheme.text(), shadow);
            y += 16;
            int shown = Math.min(maxRows, hits.size());
            for (int i = 0; i < shown; i++) {
                ModScanner.Hit hit = hits.get(i);
                int color = hit.category() == 1 ? CATEGORY_A_COLOR : CATEGORY_B_COLOR;
                String tag = hit.category() == 1 ? "[A] " : "[B] ";
                graphics.fill(px + 16, y - 2, px + 19, y + 10, color);
                String entry = tag + hit.name() + "  (" + hit.source() + ")";
                graphics.text(font, fit(entry, pw - 54), px + 26, y, color, shadow);
                y += 14;
            }
            if (hits.size() > shown) {
                graphics.text(font, "... \u0438 \u0435\u0449\u0451 " + (hits.size() - shown), px + 26, y, UiTheme.muted(), shadow);
            }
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