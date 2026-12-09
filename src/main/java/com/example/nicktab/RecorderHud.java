package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class RecorderHud {
    private RecorderHud() {}

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        RecorderService.State state = RecorderService.state();
        boolean recording = RecorderService.recording();
        boolean warning = RecorderService.warningVisible();
        boolean error = state == RecorderService.State.ERROR;
        boolean preparing = state == RecorderService.State.INSTALLING;
        if (!recording && !warning && !error && !preparing) return;

        Minecraft mc = Minecraft.getInstance();
        if (preparing) {
            String label = "Подготовка записи";
            int width = mc.font.width(label) + 24;
            int x = graphics.guiWidth() - width - 8;
            graphics.fill(x, 8, x + width, 32, 0xD9292A1D);
            graphics.fill(x, 8, x + 4, 32, 0xFFFFC45C);
            graphics.text(mc.font, label, x + 10, 15, 0xFFFFC45C, true);
            return;
        }
        if (error) {
            String label = "Ошибка записи";
            int width = 150;
            int x = graphics.guiWidth() - width - 8;
            graphics.fill(x, 8, x + width, 32, 0xE833171B);
            graphics.fill(x, 8, x + 4, 32, 0xFFFF5555);
            graphics.text(mc.font, label, x + 10, 15, 0xFFFF7777, true);
            return;
        }
        String label = switch (state) {
            case PAUSED -> "ПАУЗА";
            case STOPPING -> "СОХРАНЕНИЕ";
            default -> "● REC";
        };
        String elapsed = RecorderService.formatDuration(RecorderService.elapsedMillis());
        int warningWidth = mc.font.width("Осталось меньше 0,5 ГБ") + 24;
        int recordingWidth = mc.font.width(label) + mc.font.width(elapsed) + 24;
        int width = recording
                ? Math.max(128, Math.min(180, recordingWidth))
                : Math.max(180, Math.min(210, warningWidth));
        int x = graphics.guiWidth() - width - 8;
        int y = 8;
        int height = 24;
        graphics.fill(x, y, x + width, y + height, 0xD91A202C);
        int accent = switch (state) {
            case PAUSED -> 0xFFFFC45C;
            case STOPPING -> 0xFF85B7FF;
            default -> 0xFFFF5555;
        };
        graphics.fill(x, y, x + 4, y + height, recording ? accent : 0xFFFFB347);

        if (recording) {
            graphics.text(mc.font, label, x + 8, y + 7, accent, true);
            graphics.text(mc.font, elapsed, x + width - mc.font.width(elapsed) - 8, y + 7, 0xFFFFFFFF, true);
        } else {
            graphics.text(mc.font, RecorderService.remainingBytes() == 0L ? "Лимит 10 ГБ заполнен" : "Осталось меньше 0,5 ГБ", x + 8, y + 7, 0xFFFFC45C, true);
        }
    }
}
