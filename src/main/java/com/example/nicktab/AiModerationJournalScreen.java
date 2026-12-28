package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Local AI detection journal; screenshot files are opened without thumbnail previews. */
public final class AiModerationJournalScreen extends Screen {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());
    private final Screen parent;
    private int px, py, pw, ph;
    private String status = "";
    private List<AiModerationJournal.Entry> entries = List.of();

    public AiModerationJournalScreen(Screen parent) {
        super(Component.literal("Nexium - AI Moderation Journal"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(460, Math.max(1, width - 24));
        ph = Math.min(450, Math.max(1, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        entries = AiModerationJournal.all().stream().limit(8).toList();
        clearWidgets();
        int rowTop = py + 48;
        int rowHeight = Math.max(38, Math.min(48, (ph - 96) / 8));
        for (int i = 0; i < entries.size(); i++) {
            AiModerationJournal.Entry entry = entries.get(i);
            int index = i;
            if (!entry.screenshots().isEmpty()) {
                addRenderableWidget(Button.builder(Component.literal("Скриншот"),
                        button -> openScreenshot(entries.get(index).screenshots()))
                        .bounds(px + pw - 180, rowTop + i * rowHeight + 10, 96, 20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Удалить"),
                    button -> deleteEntry(entries.get(index)))
                    .bounds(px + pw - 78, rowTop + i * rowHeight + 10, 66, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("← Назад"),
                button -> minecraft.gui.setScreen(parent))
                .bounds(px + 12, py + ph - 28, pw - 24, 18).build());
    }

    private void deleteEntry(AiModerationJournal.Entry entry) {
        if (AiModerationJournal.remove(entry)) {
            status = "Обнаружение удалено из журнала.";
            init();
        } else {
            status = "Не удалось сохранить изменения журнала.";
        }
    }

    private void openScreenshot(List<String> paths) {
        for (String value : paths) {
            try {
                Path path = Path.of(value);
                if (!Files.isRegularFile(path)) continue;
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(path.toFile());
                    status = "Открыт скриншот: " + path.getFileName();
                } else status = "Не удалось открыть файл на этой платформе: " + path;
                return;
            } catch (Exception error) {
                status = "Не удалось открыть скриншот: " + error.getClass().getSimpleName();
                return;
            }
        }
        status = "Файл скриншота не найден.";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", px + 14, py + 6, UiTheme.accent(), shadow);
        graphics.text(font, "/  Журнал ИИ-модерации", px + 76, py + 6, UiTheme.text(), shadow);
        int rowTop = py + 48;
        int rowHeight = Math.max(38, Math.min(48, (ph - 96) / 8));
        if (entries.isEmpty()) {
            graphics.text(font, "Обнаружений пока нет.", px + 24, rowTop, UiTheme.muted(), shadow);
        } else {
            for (int i = 0; i < entries.size(); i++) {
                AiModerationJournal.Entry entry = entries.get(i);
                int y = rowTop + i * rowHeight;
                UiTheme.drawCard(graphics, px + 12, y, pw - 24, rowHeight - 3, false);
                String headline = entry.nickname() + " · " + String.join(" + ",
                        entry.rules().isBlank() ? java.util.List.<String>of()
                                : java.util.List.of(entry.rules().split("\\+")));
                graphics.text(font, clip(headline, 42), px + 20, y + 5, UiTheme.text(), shadow);
                String detail = DATE.format(Instant.ofEpochMilli(entry.timestamp()))
                        + " · " + entry.confidence() + " · " + entry.status()
                        + " · " + clip(entry.message(), 42);
                graphics.text(font, clip(detail, 55), px + 20, y + 19, UiTheme.muted(), shadow);
                if (entry.screenshots().isEmpty())
                    graphics.text(font, "Без скриншота", px + pw - 180, y + 19, UiTheme.muted(), shadow);
            }
        }
        if (!status.isBlank()) graphics.text(font, status, px + 16, py + ph - 52, UiTheme.accent(), shadow);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    private static String clip(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
