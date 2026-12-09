package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public final class RecorderScreen extends Screen {
    private static final int ROW_H = 66;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static Method blit12;

    private static final class Preview {
        volatile Object pending;
        volatile boolean loading;
        volatile boolean failed;
        volatile int failures;
        int width;
        int height;
        Identifier id;
    }

    private final Screen parent;
    private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "nexium-recorder-previews");
        t.setDaemon(true);
        return t;
    });
    private final Map<Path, Preview> previews = new HashMap<>();
    private List<Path> videos = List.of();
    private int px, py, pw, ph, listTop, listBottom, scroll;
    private Path confirmDelete;
    private long confirmUntil;
    private String notice = "";
    private long noticeUntil;
    private long lastRefreshCheck;
    private RecorderService.State lastState = RecorderService.State.IDLE;

    public RecorderScreen(Screen parent) {
        super(Component.literal("Nexium - Recorder"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(650, Math.max(320, width - 24));
        ph = Math.min(430, Math.max(230, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        listTop = py + 142;
        listBottom = py + ph - 42;
        refresh();
        lastState = RecorderService.state();
        lastRefreshCheck = System.currentTimeMillis();
        rebuildButtons();
    }

    private void refresh() {
        videos = RecorderService.recordings();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, videos.size() * ROW_H - (listBottom - listTop))));
    }

    private void rebuildButtons() {
        clearWidgets();
        List<RecorderService.CaptureDisplay> displays = RecorderService.captureDisplays();
        String displayLabel = displays.isEmpty() ? "Экран недоступен"
                : displays.get(RecorderService.selectedDisplayIndex()).label(RecorderService.selectedDisplayIndex(), displays.size());
        int displayButtonWidth = Math.min(184, pw - 112);
        addRenderableWidget(Button.builder(Component.literal(displayLabel), b -> {
            RecorderService.nextCaptureDisplay();
            rebuildButtons();
        }).bounds(px + pw - displayButtonWidth - 14, py + 12, displayButtonWidth, 20).build());
        int gap = 6;
        int bw = Math.max(72, (pw - 32 - gap * 2) / 3);
        int y = py + 48;
        int startX = px + (pw - (bw * 3 + gap * 2)) / 2;
        addRenderableWidget(Button.builder(Component.literal(RecorderService.recording() ? "■ Стоп" : "● Запись"), b -> {
            if (RecorderService.recording()) RecorderService.stop();
            else RecorderService.start();
            notice = RecorderService.message(); noticeUntil = System.currentTimeMillis() + 2500L;
            rebuildButtons();
        }).bounds(startX, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal(RecorderService.paused() ? "Продолжить" : "Пауза"), b -> {
            RecorderService.pauseOrResume();
            rebuildButtons();
        }).bounds(startX + bw + gap, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Кадры: " + RecorderService.captureFps()), b -> {
            RecorderService.toggleCaptureFps();
            notice = "Частота применяется к следующей записи";
            noticeUntil = System.currentTimeMillis() + 2500L;
            rebuildButtons();
        }).bounds(startX + (bw + gap) * 2, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Обновить"), b -> { refresh(); rebuildButtons(); })
                .bounds(px + pw - 92, py + ph - 30, 76, 18).build());
        addRenderableWidget(Button.builder(Component.literal("На главную"), b -> NexiumTabs.open(this, NexiumTabs.HOME))
                .bounds(px + 16, py + ph - 30, 100, 18).build());
    }

    void shutdown() {
        for (Preview preview : previews.values()) {
            if (preview.id != null) {
                try {
                    Object manager = Minecraft.getInstance().getTextureManager();
                    for (Method method : manager.getClass().getMethods()) {
                        if (method.getName().equals("release") && method.getParameterCount() == 1) {
                            method.invoke(manager, preview.id); break;
                        }
                    }
                } catch (Throwable ignored) {}
            }
            if (preview.pending != null) {
                try { preview.pending.getClass().getMethod("close").invoke(preview.pending); } catch (Throwable ignored) {}
            }
        }
        previews.clear();
        loader.shutdownNow();
    }

    private static String onOff(boolean value) { return value ? "ВКЛ" : "ВЫКЛ"; }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateLiveState();
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", px + 18, py + 17, UiTheme.accent(), shadow);
        if (pw >= 510) graphics.text(font, "/ Записи экрана", px + 18 + font.width("NEXIUM") + 6, py + 17, UiTheme.muted(), shadow);
        graphics.fill(px + 12, py + 40, px + pw - 12, py + 41, UiTheme.sep());

        String state = switch (RecorderService.state()) {
            case INSTALLING -> RecorderService.message();
            case ARMING -> "";
            case RECORDING -> "Идёт запись · " + RecorderService.formatDuration(RecorderService.elapsedMillis());
            case PAUSED -> "Пауза · " + RecorderService.formatDuration(RecorderService.elapsedMillis());
            case STOPPING -> "Сохранение видео...";
            case ERROR -> "Ошибка: " + RecorderService.message();
            default -> "Готово к записи";
        };
        int statusColor = switch (RecorderService.state()) {
            case RECORDING -> 0xFFFF6666;
            case PAUSED -> 0xFFFFC45C;
            case STOPPING -> 0xFF85B7FF;
            case ERROR -> 0xFFFF7777;
            default -> UiTheme.text();
        };
        graphics.fill(px + 14, py + 72, px + pw - 14, py + 95,
                RecorderService.state() == RecorderService.State.RECORDING ? 0x553F171B
                        : RecorderService.state() == RecorderService.State.PAUSED ? 0x553C2D14 : 0x33242A36);
        graphics.fill(px + 14, py + 72, px + 17, py + 95, statusColor);
        graphics.text(font, state, px + 23, py + 80, statusColor, true);
        graphics.text(font, "Хранилище: " + RecorderService.formatBytes(RecorderService.usedBytes())
                + " / 10,00 ГБ", px + 18, py + 101, UiTheme.muted(), shadow);
        graphics.text(font, "Запись сохраняется без звука", px + 18, py + 117, UiTheme.muted(), shadow);

        if (videos.isEmpty()) {
            graphics.text(font, "Сохранённых записей пока нет.", px + 20, listTop + 8, UiTheme.muted(), shadow);
        } else {
            graphics.enableScissor(px + 14, listTop, px + pw - 14, listBottom);
            int first = Math.max(0, scroll / ROW_H);
            int last = Math.min(videos.size(), (scroll + listBottom - listTop + ROW_H - 1) / ROW_H);
            for (int i = first; i < last; i++) {
                Path video = videos.get(i);
                int y = listTop + i * ROW_H - scroll;
                int x = px + 18;
                int thumbW = 92, thumbH = 52;
                UiTheme.drawCard(graphics, x, y, pw - 36, ROW_H - 5, true);
                Preview preview = previews.computeIfAbsent(video, p -> new Preview());
                requestPreview(video, preview);
                if (preview.pending != null && preview.id == null) upload(preview);
                graphics.fill(x + 5, y + 5, x + 5 + thumbW, y + 5 + thumbH, 0xFF0B1018);
                if (preview.id != null) drawPreview(graphics, preview, x + 5, y + 5, thumbW, thumbH);
                else {
                    String previewLabel = preview.failed ? "Повторить"
                            : RecorderService.thumbnailInProgress(video) ? "Кадр…" : "…";
                    graphics.text(font, previewLabel, x + 5 + (thumbW - font.width(previewLabel)) / 2,
                            y + 27, preview.failed ? UiTheme.accent() : UiTheme.muted(), shadow);
                }

                int actionX = rowActionsX(x);
                int actionWidth = 94;
                int buttonColor = mouseX >= actionX && mouseX < actionX + actionWidth
                        && mouseY >= y + 5 && mouseY < y + 23
                        ? (UiTheme.light() ? 0xFFB9C2D6 : 0xFF46566B)
                        : (UiTheme.light() ? 0xFFD4DAE8 : 0xFF273345);
                graphics.fill(actionX, y + 5, actionX + actionWidth, y + 23, buttonColor);
                String copyLabel = "Копировать";
                graphics.text(font, copyLabel, actionX + (actionWidth - font.width(copyLabel)) / 2,
                        y + 10, UiTheme.text(), shadow);
                String name = video.getFileName().toString().replace(".mp4", "");
                String date = DATE.format(Instant.ofEpochMilli(modified(video)).atZone(ZoneId.systemDefault()));
                String details = date + " · " + RecorderService.formatDuration(RecorderService.durationMillis(video))
                        + " · " + RecorderService.formatBytes(size(video));
                int tx = x + 106;
                int textWidth = Math.max(20, actionX - tx - 8);
                graphics.text(font, trimToWidth(name, textWidth), tx, y + 10, UiTheme.text(), shadow);
                graphics.text(font, trimToWidth(details, textWidth), tx, y + 27, UiTheme.muted(), shadow);
                String open = "Открыть";
                graphics.text(font, open, actionX, y + 33, UiTheme.accent(), shadow);
                String del = confirmDelete != null && confirmDelete.equals(video) && System.currentTimeMillis() < confirmUntil
                        ? "Удалить?" : "Удалить";
                graphics.text(font, del, actionX + 52, y + 33, del.endsWith("?") ? 0xFFFF7777 : UiTheme.muted(), shadow);
            }
            graphics.disableScissor();
        }
        if (RecorderService.warningVisible()) {
            graphics.text(font, "В хранилище осталось меньше 0,5 ГБ", px + 18, py + ph - 50, 0xFFFFB347, shadow);
        }
        if (System.currentTimeMillis() < noticeUntil) {
            graphics.text(font, notice, px + (pw - font.width(notice)) / 2, py + ph - 50, UiTheme.accent(), shadow);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void updateLiveState() {
        long now = System.currentTimeMillis();
        if (now - lastRefreshCheck < 500L) return;
        lastRefreshCheck = now;
        RecorderService.State current = RecorderService.state();
        if (current != lastState) {
            boolean recordingEnded = (lastState == RecorderService.State.RECORDING
                    || lastState == RecorderService.State.PAUSED || lastState == RecorderService.State.STOPPING)
                    && current != RecorderService.State.RECORDING && current != RecorderService.State.PAUSED
                    && current != RecorderService.State.STOPPING;
            lastState = current;
            if (recordingEnded) refresh();
            rebuildButtons();
        }
        List<Path> latest = RecorderService.recordings();
        if (!latest.equals(videos)) {
            videos = latest;
            scroll = Math.max(0, Math.min(scroll, Math.max(0, videos.size() * ROW_H - (listBottom - listTop))));
            rebuildButtons();
        }
    }

    private void requestPreview(Path video, Preview preview) {
        if (preview.loading || preview.failed || preview.id != null) return;
        RecorderService.ensureThumbnail(video);
        Path image = RecorderService.thumbnail(video);
        if (!Files.isRegularFile(image)) {
            preview.failed = RecorderService.thumbnailFailed(video);
            return;
        }
        preview.loading = true;
        loader.submit(() -> {
            try (InputStream in = Files.newInputStream(image)) {
                Object nativeImage = Class.forName("com.mojang.blaze3d.platform.NativeImage")
                        .getMethod("read", InputStream.class).invoke(null, in);
                preview.width = (Integer) nativeImage.getClass().getMethod("getWidth").invoke(nativeImage);
                preview.height = (Integer) nativeImage.getClass().getMethod("getHeight").invoke(nativeImage);
                preview.pending = nativeImage;
            } catch (Throwable error) {
                preview.loading = false;
                if (preview.failures++ == 0) RecorderService.regenerateThumbnail(video);
                else preview.failed = true;
            }
        });
    }

    private void upload(Preview preview) {
        Object image = preview.pending;
        if (image == null || preview.id != null) return;
        preview.pending = null;
        try {
            Class<?> type = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
            Object texture = null;
            for (Constructor<?> constructor : type.getConstructors()) {
                Class<?>[] p = constructor.getParameterTypes();
                if (p.length == 1 && p[0].isAssignableFrom(image.getClass())) {
                    texture = constructor.newInstance(image); break;
                }
                if (p.length == 2 && p[1].isAssignableFrom(image.getClass())) {
                    if (p[0] == Supplier.class) {
                        texture = constructor.newInstance((Supplier<String>) () -> "nexium-recorder", image); break;
                    }
                    if (p[0] == String.class) {
                        texture = constructor.newInstance("nexium-recorder", image); break;
                    }
                }
            }
            if (texture == null) throw new IllegalStateException("DynamicTexture constructor unavailable");
            Identifier id = Identifier.fromNamespaceAndPath("nicktab", "recording/" + System.identityHashCode(preview));
            Object manager = Minecraft.getInstance().getTextureManager();
            for (Method method : manager.getClass().getMethods()) {
                if (method.getName().equals("register") && method.getParameterCount() == 2
                        && method.getParameterTypes()[0] == Identifier.class) {
                    method.invoke(manager, id, texture); preview.id = id; return;
                }
            }
            throw new IllegalStateException("TextureManager.register unavailable");
        } catch (Throwable error) {
            try { image.getClass().getMethod("close").invoke(image); } catch (Throwable ignored) {}
            preview.failed = true;
        }
    }

    private String trimToWidth(String value, int maxWidth) {
        String ellipsis = "…";
        if (font.width(value) <= maxWidth) return value;
        while (!value.isEmpty() && font.width(value + ellipsis) > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value.isEmpty() ? "" : value + ellipsis;
    }

    private int rowActionsX(int rowX) {
        int shiftLeft = Math.min(30, Math.max(0, (pw - 380) / 9));
        return rowX + pw - 112 - shiftLeft;
    }

    private void copyRecording(Path video) {
        Minecraft mc = Minecraft.getInstance();
        Thread worker = new Thread(() -> {
            boolean copied = ClipboardUtil.copyFile(video);
            mc.execute(() -> {
                notice = copied ? "Видео скопировано: " + video.getFileName() : "Не удалось скопировать видео";
                noticeUntil = System.currentTimeMillis() + 2500L;
            });
        }, "nexium-copy-recording");
        worker.setDaemon(true);
        worker.start();
    }

    private void drawPreview(GuiGraphicsExtractor graphics, Preview preview, int x, int y, int w, int h) {
        try {
            if (blit12 == null) {
                for (Method method : graphics.getClass().getMethods()) {
                    if (method.getName().equals("blit") && method.getParameterCount() == 12) { blit12 = method; break; }
                }
            }
            if (blit12 == null || preview.width <= 0 || preview.height <= 0) return;
            double scale = Math.min((double) w / preview.width, (double) h / preview.height);
            int dw = (int) Math.round(preview.width * scale), dh = (int) Math.round(preview.height * scale);
            int dx = x + (w - dw) / 2, dy = y + (h - dh) / 2;
            Class<?>[] p = blit12.getParameterTypes();
            int[] n = {dx, dy, 0, 0, dw, dh, preview.width, preview.height, preview.width, preview.height};
            Object[] args = new Object[12]; args[0] = RenderPipelines.GUI_TEXTURED; args[1] = preview.id;
            for (int i = 0; i < n.length; i++) args[i + 2] = p[i + 2] == float.class ? (Object) Float.valueOf(n[i]) : Integer.valueOf(n[i]);
            blit12.invoke(graphics, args);
        } catch (Throwable ignored) {}
    }

    private static long size(Path p) { try { return Files.size(p); } catch (Exception e) { return 0L; } }
    private static long modified(Path p) { try { return Files.getLastModifiedTime(p).toMillis(); } catch (Exception e) { return 0L; } }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && event.y() >= listTop && event.y() < listBottom) {
            int index = (int) ((event.y() - listTop + scroll) / ROW_H);
            if (index >= 0 && index < videos.size()) {
                Path video = videos.get(index);
                int x = px + 18;
                int rowY = listTop + index * ROW_H - scroll;
                int actionX = rowActionsX(x);
                Preview preview = previews.computeIfAbsent(video, p -> new Preview());
                boolean onPreview = event.x() >= x + 5 && event.x() < x + 97
                        && event.y() >= rowY + 5 && event.y() < rowY + 57;
                if (preview.failed && onPreview) {
                    RecorderService.regenerateThumbnail(video);
                    preview.failed = false;
                    preview.loading = false;
                    preview.failures = 0;
                    return true;
                }
                if (event.x() >= actionX && event.x() < actionX + 94
                        && event.y() >= rowY + 5 && event.y() < rowY + 23) {
                    copyRecording(video);
                    return true;
                }
                if (onPreview) {
                    RecorderService.open(video);
                    return true;
                }
                if (event.y() >= rowY + 28 && event.y() < rowY + 54
                        && event.x() >= actionX && event.x() < actionX + 50) {
                    RecorderService.open(video);
                    return true;
                }
                if (event.y() >= rowY + 28 && event.y() < rowY + 54
                        && event.x() >= actionX + 52 && event.x() < actionX + 94) {
                    if (confirmDelete != null && confirmDelete.equals(video)
                            && System.currentTimeMillis() < confirmUntil) {
                        RecorderService.delete(video);
                        confirmDelete = null;
                        refresh();
                    } else {
                        confirmDelete = video;
                        confirmUntil = System.currentTimeMillis() + 2500L;
                    }
                    return true;
                }
                if (event.x() >= x && event.x() < x + pw - 130) {
                    RecorderService.open(video);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseY >= listTop && mouseY < listBottom) {
            scroll = Math.max(0, Math.min(Math.max(0, videos.size() * ROW_H - (listBottom - listTop)),
                    scroll - (int) Math.round(verticalAmount * ROW_H * 2)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void onClose() {
        shutdown();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
