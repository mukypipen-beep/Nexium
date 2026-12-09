package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class RecorderHud {
    private RecorderHud() {}

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        boolean recording = RecorderService.recording();
        boolean warning = RecorderService.warningVisible();
        if (!recording && !warning) return;

        Minecraft mc = Minecraft.getInstance();
        int width = Math.min(230, mc.font.width("Осталось меньше 0,5 ГБ") + 24);
        int x = graphics.guiWidth() - width - 10;
        int y = 10;
        int height = recording ? 38 : 24;
        graphics.fill(x, y, x + width, y + height, 0xD91A202C);
        graphics.fill(x, y, x + 3, y + height, recording ? 0xFFFF5555 : 0xFFFFB347);

        if (recording) {
            String label = RecorderService.paused() ? "ПАУЗА" : "REC";
            int color = RecorderService.paused() ? 0xFFFFC45C : 0xFFFF6666;
            graphics.text(mc.font, label, x + 10, y + 7, color, true);
            String elapsed = RecorderService.formatDuration(RecorderService.elapsedMillis());
            graphics.text(mc.font, elapsed, x + width - mc.font.width(elapsed) - 10, y + 7, 0xFFFFFFFF, true);
            graphics.text(mc.font, "F9 — стоп   F10 — пауза", x + 10, y + 22, 0xFFB8C2D2, false);
        } else {
            graphics.text(mc.font, RecorderService.remainingBytes() == 0L ? "Лимит 10 ГБ заполнен" : "Осталось меньше 0,5 ГБ", x + 10, y + 8, 0xFFFFC45C, true);
        }
    }
}
