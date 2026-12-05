package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.regex.Pattern;

public final class IpLookupScreen extends Screen {
    private static final Pattern VALID_NICK =
            Pattern.compile("[A-Za-z0-9_]{1,16}");

    private final Screen parent;

    private int px, py, pw, ph;
    private EditBox nicknameInput;

    public IpLookupScreen(Screen parent) {
        super(Component.literal("Nexium IP"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = ModSettings.panelWidth(width);
        ph = ModSettings.panelHeight(height);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        clearWidgets();

        nicknameInput = new EditBox(
                font, px + 20, py + 76, Math.min(260, pw - 150), 20,
                Component.literal("Nickname")
        );
        nicknameInput.setMaxLength(16);
        nicknameInput.setHint(Component.literal("Введите ник игрока"));
        addRenderableWidget(nicknameInput);

        addRenderableWidget(Button.builder(
                Component.literal("Проверить"),
                button -> checkNickname()
        ).bounds(px + 290, py + 76, 100, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Назад"),
                button -> NexiumTabs.open(this, NexiumTabs.RULES)
        ).bounds(px + 16, py + ph - 30, 90, 18).build());
    }

    private void checkNickname() {
        String nick = nicknameInput.getValue().trim();

        if (!VALID_NICK.matcher(nick).matches()) {
            return;
        }

        if (minecraft == null || minecraft.player == null) {
            return;
        }

        IpLookupManager.begin(nick);
        minecraft.player.connection.sendCommand("dupeip " + nick);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);

        boolean shadow = !UiTheme.light();

        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        graphics.text(
                font, "/  IP", px + 18 + font.width("NEXIUM") + 6,
                py + 17, UiTheme.muted(), shadow
        );

        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        graphics.text(
                font, "Проверка связанных аккаунтов через /dupeip",
                px + 20, py + 51, UiTheme.muted(), shadow
        );

        graphics.text(
                font, "Результаты проверки:",
                px + 20, py + 112, UiTheme.accent(), shadow
        );

        if (IpLookupManager.isActive()) {
            graphics.text(
                    font, "Ожидание ответа сервера...",
                    px + 20, py + 130, 0xFFFFC857, shadow
            );
        }

        List<IpLookupManager.Entry> results = IpLookupManager.getResults();

        int y = py + 134;
        int shown = 0;

        for (IpLookupManager.Entry entry : results) {
            if (shown >= 14 || y > py + ph - 48) {
                break;
            }

            int color = switch (entry.status()) {
                case ONLINE -> 0xFF55D755;
                case OFFLINE -> 0xFFFF5555;
                case BANNED -> 0xFFAA0000;
                default -> UiTheme.text();
            };

            String status = switch (entry.status()) {
                case ONLINE -> "Онлайн";
                case OFFLINE -> "Оффлайн";
                case BANNED -> "Забанен";
                default -> "Неизвестно";
            };

            graphics.text(
                    font, entry.nickname() + "  —  " + status,
                    px + 22, y, color, shadow
            );

            y += 16;
            shown++;
        }

        if (results.isEmpty() && !IpLookupManager.isActive()) {
            graphics.text(
                    font, "Пока нет результатов проверки.",
                    px + 20, py + 134, UiTheme.muted(), shadow
            );
        }

        if (results.size() > shown) {
            graphics.text(
                    font, "И ещё " + (results.size() - shown),
                    px + 22, y, UiTheme.muted(), shadow
            );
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
