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
        if (!recording && !warning) return;

        Minecraft mc = Minecraft.getInstance();
        String label = switch (state) {
            case PAUSED -> "ПАУЗА";
            case STOPPING -> "СОХРАНЕНИЕ ВИДЕО";
            default -> "● ИДЁТ ЗАПИСЬ";
        };
        String elapsed = RecorderService.formatDuration(RecorderService.elapsedMillis());
        int warningWidth = mc.font.width("Осталось меньше 0,5 ГБ") + 24;
        int recordingWidth = mc.font.width(label) + mc.font.width(elapsed) + 34;
        int width = Math.max(210, Math.min(300, recording ? recordingWidth : warningWidth));
        int x = graphics.guiWidth() - width - 10;
        int y = 10;
        int height = recording ? 34 : 24;
        graphics.fill(x, y, x + width, y + height, 0xD91A202C);
        int accent = switch (state) {
            case PAUSED -> 0xFFFFC45C;
            case STOPPING -> 0xFF85B7FF;
            default -> 0xFFFF5555;
        };
        graphics.fill(x, y, x + 4, y + height, recording ? accent : 0xFFFFB347);

        if (recording) {
            graphics.text(mc.font, label, x + 10, y + 9, accent, true);
            graphics.text(mc.font, elapsed, x + width - mc.font.width(elapsed) - 10, y + 9, 0xFFFFFFFF, true);
        } else {
            graphics.text(mc.font, RecorderService.remainingBytes() == 0L ? "Лимит 10 ГБ заполнен" : "Осталось меньше 0,5 ГБ", x + 10, y + 8, 0xFFFFC45C, true);
        }
    }
}
