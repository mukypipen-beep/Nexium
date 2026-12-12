package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class RecorderHud {
    private static volatile boolean startupNoticePending;
    private static volatile long startupNoticeUntil;

    private RecorderHud() {}

    /** Queue the one-time startup notice; it is shown on the first in-game HUD frame. */
    public static void showStartupComplete() {
        startupNoticePending = true;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        long now = System.currentTimeMillis();
        if (startupNoticePending) {
            startupNoticePending = false;
            startupNoticeUntil = now + 2_200L;
        }
        if (now < startupNoticeUntil) {
            Minecraft mc = Minecraft.getInstance();
            String label = "NEXIUM ГОТОВ";
            int width = Math.max(128, Math.min(180, mc.font.width(label) + 20));
            int x = graphics.guiWidth() - width - 8;
            graphics.fill(x, 8, x + width, 32, 0xD91A202C);
            graphics.fill(x, 8, x + 4, 32, 0xFF65D6A5);
            graphics.text(mc.font, label, x + 10, 15, 0xFF65D6A5, true);
            return;
        }

        RecorderService.State state = RecorderService.state();
        boolean recording = RecorderService.recording();
        boolean warning = RecorderService.warningVisible();
        boolean preparing = state == RecorderService.State.INSTALLING;
        boolean error = state == RecorderService.State.ERROR;
        if (!recording && !warning && !error && !preparing) return;

        Minecraft mc = Minecraft.getInstance();
        if (preparing) {
            String label = "ПОДГОТОВКА";
            int width = mc.font.width(label) + 20;
            int x = graphics.guiWidth() - width - 8;
            graphics.fill(x, 8, x + width, 28, 0xD91A202C);
            graphics.fill(x, 8, x + 3, 28, 0xFFFFB347);
            graphics.text(mc.font, label, x + 8, 14, 0xFFFFC45C, true);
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
