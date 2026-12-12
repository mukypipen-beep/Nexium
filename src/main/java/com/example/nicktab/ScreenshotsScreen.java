package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Screenshot gallery. Pictures are the original files from the game's screenshots folder,
 * loaded only while this tab is open and only for the tiles that are on screen.
 */
public final class ScreenshotsScreen extends Screen {
    private static final int MAX_FILES = 200;
    private static final int GAP = 8;
    private static final int FOOTER = 18;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM HH:mm");

    private static Method blit12;

    private static final class Tile {
        volatile Object pending;
        volatile boolean loading;
        volatile boolean failed;
        volatile int imgW;
        volatile int imgH;
        boolean ready;
        Identifier id;
    }

    private final Screen parent;
    private final ExecutorService pool = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "nicktab-screenshots");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<Path, Tile> tiles = new HashMap<>();
    private List<Path> files = new ArrayList<>();
    private int counter;

    private int px;
    private int py;
    private int pw;
    private int ph;
    private int left;
    private int right;
    private int top;
    private int bottom;
    private int cols;
    private int tileW;
    private int tileImgH;
    private int rowH;
    private int visibleRows;
    private int scrollOffset;

    private Path pendingDelete;
    private long pendingDeleteUntil;
    private String notice = "";
    private long noticeUntil;
    private Path viewing;
    private Path pendingBlankSource;
    private Path pendingBlankOutputDirectory;

    public ScreenshotsScreen(Screen parent) {
        super(Component.literal("Nexium - Screenshots"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = ModSettings.panelWidth(width);
        ph = ModSettings.panelHeight(height);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        loadFileList();
        layout();
        rebuildButtons();
    }

    private void loadFileList() {
        files = new ArrayList<>();
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                .sorted(Comparator.comparingLong(ScreenshotsScreen::modified).reversed())
                .limit(MAX_FILES)
                .forEach(files::add);
        } catch (IOException ignored) {
            // an unreadable folder is shown as empty
        }
    }

    private void layout() {
        releaseTiles();
        cols = ModSettings.getScreenshotColumns();
        left = px + 24;
        right = px + pw - 24;
        top = py + 52;
        bottom = py + ph - 40;
        tileW = (right - left - GAP * (cols - 1)) / cols;
        tileImgH = tileW * 9 / 16;
        rowH = tileImgH + FOOTER + GAP;
        visibleRows = Math.max(1, (bottom - top + GAP) / rowH);
        scrollOffset = 0;
    }

    private void rebuildButtons() {
        clearWidgets();
        addRenderableWidget(Button.builder(Component.literal("На главную"), button -> NexiumTabs.open(this, NexiumTabs.HOME))
            .bounds(px + 16, py + ph - 30, 96, 18).build());
        int columnsButtonX = px + pw - 16 - 130;
        addRenderableWidget(Button.builder(Component.literal("Белый лист"), button -> createBlankCanvas())
            .bounds(columnsButtonX - 104, py + ph - 30, 98, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Плитки в ряд: " + ModSettings.getScreenshotColumns()), button -> {
            int next = ModSettings.getScreenshotColumns() >= 8 ? 3 : ModSettings.getScreenshotColumns() + 1;
            ModSettings.setScreenshotColumns(next);
            layout();
            rebuildButtons();
        }).bounds(columnsButtonX, py + ph - 30, 130, 18).build());

        if (viewing != null) {
            addRenderableWidget(Button.builder(Component.literal("Редактировать"), button -> openEditor())
                .bounds(px + (pw - 120) / 2, py + ph - 30, 120, 18).build());
        }
    }

    private static long modified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException error) {
            return 0L;
        }
    }

    // ---------- loading the original pictures ----------

    private void request(Path path, Tile tile) {
        if (tile.loading || tile.ready || tile.failed) {
            return;
        }
        tile.loading = true;
        pool.submit(() -> {
            try (InputStream in = Files.newInputStream(path)) {
                Object image = Class.forName("com.mojang.blaze3d.platform.NativeImage")
                    .getMethod("read", InputStream.class)
                    .invoke(null, in);
                tile.imgW = (Integer) image.getClass().getMethod("getWidth").invoke(image);
                tile.imgH = (Integer) image.getClass().getMethod("getHeight").invoke(image);
                tile.pending = image;
            } catch (Throwable error) {
                tile.failed = true;
            }
        });
    }

    /** Turns the decoded picture into a game texture (main thread, one per frame). */
    private void upload(Tile tile) {
        Object image = tile.pending;
        if (image == null || tile.ready || tile.failed) {
            return;
        }
        tile.pending = null;
        try {
            Object texture = newDynamicTexture(image);
            makeSmooth(texture);
            Identifier id = Identifier.fromNamespaceAndPath("nicktab", "shot/" + (counter++));
            registerTexture(id, texture);
            tile.id = id;
            tile.ready = true;
        } catch (Throwable error) {
            closeQuietly(image);
            tile.failed = true;
        }
    }

    private static void closeQuietly(Object closeable) {
        try {
            closeable.getClass().getMethod("close").invoke(closeable);
        } catch (Throwable ignored) {
            // nothing to free
        }
    }

    private static Object newDynamicTexture(Object nativeImage) throws Exception {
        Class<?> type = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
        for (Constructor<?> constructor : type.getConstructors()) {
            Class<?>[] params = constructor.getParameterTypes();
            if (params.length == 1 && params[0].isAssignableFrom(nativeImage.getClass())) {
                return constructor.newInstance(nativeImage);
            }
            if (params.length == 2 && params[1].isAssignableFrom(nativeImage.getClass())) {
                if (params[0] == Supplier.class) {
                    Supplier<String> label = () -> "nicktab";
                    return constructor.newInstance(label, nativeImage);
                }
                if (params[0] == String.class) {
                    return constructor.newInstance("nicktab", nativeImage);
                }
            }
        }
        throw new IllegalStateException("No suitable DynamicTexture constructor");
    }

    /** Smooth scaling instead of hard pixels. Works with both the old and the new filter API. */
    private static void makeSmooth(Object texture) {
        for (Method method : texture.getClass().getMethods()) {
            if (!method.getName().equals("setFilter")) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            Object[] args = new Object[params.length];
            boolean usable = true;
            for (int i = 0; i < params.length; i++) {
                if (params[i] == boolean.class) {
                    args[i] = i == 0;
                } else if (params[i].isEnum()) {
                    args[i] = enumConstant(params[i], "LINEAR");
                    usable &= args[i] != null;
                } else {
                    usable = false;
                }
            }
            if (!usable) {
                continue;
            }
            try {
                method.invoke(texture, args);
                return;
            } catch (Throwable ignored) {
                // try the next overload
            }
        }
    }

    private static Object enumConstant(Class<?> type, String name) {
        for (Object constant : type.getEnumConstants()) {
            if (((Enum<?>) constant).name().equals(name)) {
                return constant;
            }
        }
        return null;
    }

    private static void registerTexture(Identifier id, Object texture) throws Exception {
        Object manager = Minecraft.getInstance().getTextureManager();
        for (Method method : manager.getClass().getMethods()) {
            if (method.getName().equals("register") && method.getParameterCount() == 2
                && method.getParameterTypes()[0] == Identifier.class) {
                method.invoke(manager, id, texture);
                return;
            }
        }
        throw new IllegalStateException("TextureManager.register not found");
    }

    private static void releaseTexture(Identifier id) {
        try {
            Object manager = Minecraft.getInstance().getTextureManager();
            for (Method method : manager.getClass().getMethods()) {
                if (method.getName().equals("release") && method.getParameterCount() == 1
                    && method.getParameterTypes()[0] == Identifier.class) {
                    method.invoke(manager, id);
                    return;
                }
            }
        } catch (Throwable ignored) {
            // the game cleans the texture up later
        }
    }

    private void freeTile(Tile tile) {
        if (tile.id != null) {
            releaseTexture(tile.id);
            tile.id = null;
        }
        Object leftover = tile.pending;
        tile.pending = null;
        if (leftover != null) {
            closeQuietly(leftover);
        }
    }

    private void releaseTiles() {
        for (Tile tile : tiles.values()) {
            freeTile(tile);
        }
        tiles.clear();
    }

    /** Frees every texture and stops the loader. Called whenever this tab is left. */
    void shutdown() {
        releaseTiles();
        pool.shutdownNow();
    }

    // ---------- drawing ----------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();
        graphics.text(font, "NEXIUM", px + 18, py + (20 - font.lineHeight) / 2, UiTheme.accent(), shadow);
        graphics.text(font, "/  \u0421\u043A\u0440\u0438\u043D\u0448\u043E\u0442\u044B", px + 18 + font.width("NEXIUM") + 6, py + (20 - font.lineHeight) / 2, UiTheme.muted(), shadow);
        

        if (viewing != null) {
            drawViewer(graphics, shadow);
        } else if (files.isEmpty()) {
            graphics.text(font, "\u0412 \u043F\u0430\u043F\u043A\u0435 screenshots \u043F\u043E\u043A\u0430 \u043F\u0443\u0441\u0442\u043E. \u0421\u0434\u0435\u043B\u0430\u0439\u0442\u0435 \u0441\u043A\u0440\u0438\u043D\u0448\u043E\u0442 \u043D\u0430 F2.", left, top + 6, UiTheme.text(), shadow);
        } else {
            drawGrid(graphics, mouseX, mouseY, shadow);
        }

        if (System.currentTimeMillis() < noticeUntil) {
            graphics.text(font, notice, px + (pw - font.width(notice)) / 2, py + ph - 26, UiTheme.accent(), shadow);
        }
        tryOpenBlankEditor();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    private void createBlankCanvas() {
        if (pendingBlankSource != null) return;
        try {
            Path outputDirectory = FabricLoader.getInstance().getGameDir().resolve("screenshots");
            Files.createDirectories(outputDirectory);
            String stamp = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
            Path blank = outputDirectory.resolve("Nexium_Blank_" + stamp + ".png");
            int suffix = 2;
            while (Files.exists(blank)) {
                blank = outputDirectory.resolve("Nexium_Blank_" + stamp + "_" + suffix++ + ".png");
            }
            BufferedImage image = new BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D graphics = image.createGraphics();
            graphics.setColor(java.awt.Color.WHITE);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            graphics.dispose();
            try {
                ImageIO.write(image, "png", blank.toFile());
            } finally {
                image.flush();
            }
            pendingBlankSource = blank;
            pendingBlankOutputDirectory = outputDirectory;
            request(blank, tiles.computeIfAbsent(blank, key -> new Tile()));
            showNotice("Создан чистый лист 1920×1080");
        } catch (IOException error) {
            showNotice("Не удалось создать белый лист");
        }
    }

    private void tryOpenBlankEditor() {
        Path source = pendingBlankSource;
        if (source == null) return;
        Tile tile = tiles.computeIfAbsent(source, key -> new Tile());
        request(source, tile);
        if (tile.pending != null) upload(tile);
        if (tile.ready && tile.id != null) {
            pendingBlankSource = null;
            Path outputDirectory = pendingBlankOutputDirectory;
            pendingBlankOutputDirectory = null;
            minecraft.gui.setScreen(new ScreenshotEditorScreen(this, source, tile.id,
                tile.imgW, tile.imgH, outputDirectory, true));
        } else if (tile.failed) {
            pendingBlankSource = null;
            pendingBlankOutputDirectory = null;
            showNotice("Не удалось открыть белый лист");
            try { Files.deleteIfExists(source); } catch (IOException ignored) {}
        }
    }

    private void drawGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean shadow) {
        int totalRows = (files.size() + cols - 1) / cols;
        int viewportHeight = bottom - top;
        int maxScroll = Math.max(0, totalRows * rowH - GAP - viewportHeight);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        int firstRow = Math.min(totalRows, scrollOffset / rowH);
        int lastRow = Math.min(totalRows, (scrollOffset + viewportHeight + rowH - 1) / rowH);
        int first = firstRow * cols;
        int last = Math.min(files.size(), lastRow * cols);

        // only the tiles that are on screen keep a texture
        Set<Path> visible = new HashSet<>(files.subList(first, last));
        Iterator<Map.Entry<Path, Tile>> iterator = tiles.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Path, Tile> entry = iterator.next();
            if (!visible.contains(entry.getKey()) && !entry.getKey().equals(viewing)) {
                freeTile(entry.getValue());
                iterator.remove();
            }
        }

        // Keep every tile, including its footer and action icons, inside the gallery viewport.
        // Keep a small inner margin around the first row/column so their violet borders are not clipped.
        graphics.enableScissor(px + 20, py + 44, Math.min(px + pw - 12, right + 2), Math.min(py + ph - 12, bottom + 1));
        boolean uploadedThisFrame = false;
        for (int index = first; index < last; index++) {
            Path path = files.get(index);
            int col = index % cols;
            int row = index / cols;
            int x = left + col * (tileW + GAP);
            int y = top + row * rowH - scrollOffset;

            Tile tile = tiles.computeIfAbsent(path, key -> new Tile());
            request(path, tile);
            if (tile.pending != null && !uploadedThisFrame) {
                upload(tile);
                uploadedThisFrame = true;
            }

            graphics.fill(x - 1, y - 1, x + tileW + 1, y + tileImgH + FOOTER, UiTheme.sep());
            graphics.fill(x, y, x + tileW, y + tileImgH + FOOTER - 1, UiTheme.light() ? 0xFFE9EDF5 : 0xFF121722);
            if (tile.ready && tile.id != null) {
                drawPicture(graphics, tile, x, y, tileW, tileImgH);
            } else {
                String label = tile.failed ? "?" : "...";
                graphics.text(font, label, x + (tileW - font.width(label)) / 2, y + tileImgH / 2 - 4, UiTheme.muted(), shadow);
            }

            int footerY = y + tileImgH;
            String date = DATE_FORMAT.format(LocalDateTime.ofInstant(Instant.ofEpochMilli(modified(path)), ZoneId.systemDefault()));
            graphics.text(font, date, x + 4, footerY + 5, UiTheme.muted(), shadow);
            drawCopyIcon(graphics, x + tileW - 34, footerY + 2, isOver(mouseX, mouseY, x + tileW - 34, footerY + 2));
            boolean confirm = path.equals(pendingDelete) && System.currentTimeMillis() < pendingDeleteUntil;
            drawTrashIcon(graphics, x + tileW - 17, footerY + 2, isOver(mouseX, mouseY, x + tileW - 17, footerY + 2), confirm);
        }
        graphics.disableScissor();

        if (maxScroll > 0) {
            int barX = px + pw - 16;
            graphics.fill(barX, top, barX + 3, bottom, UiTheme.sep());
            int trackH = bottom - top;
            int contentH = totalRows * rowH - GAP;
            int thumbH = Math.max(18, trackH * viewportHeight / Math.max(viewportHeight, contentH));
            int thumbY = top + (trackH - thumbH) * scrollOffset / maxScroll;
            graphics.fill(barX, thumbY, barX + 3, thumbY + thumbH, UiTheme.accent());
        }
    }

    private void drawViewer(GuiGraphicsExtractor graphics, boolean shadow) {
        int areaW = pw - 48;
        int areaH = bottom - top;
        Tile tile = tiles.computeIfAbsent(viewing, key -> new Tile());
        request(viewing, tile);
        if (tile.pending != null) {
            upload(tile);
        }
        graphics.fill(left - 1, top - 1, left + areaW + 1, top + areaH + 1, UiTheme.sep());
        if (tile.ready && tile.id != null) {
            drawPicture(graphics, tile, left, top, areaW, areaH);
        } else {
            String label = tile.failed ? "?" : "...";
            graphics.text(font, label, left + areaW / 2, top + areaH / 2, UiTheme.muted(), shadow);
        }
        String hint = "Клик или Esc — закрыть";
        graphics.text(font, hint, px + (pw - font.width(hint)) / 2, py + ph - 48, UiTheme.muted(), shadow);
    }

    /** Draws the whole original picture, scaled to fit the box without distortion. */
    private void drawPicture(GuiGraphicsExtractor graphics, Tile tile, int x, int y, int w, int h) {
        if (tile.imgW <= 0 || tile.imgH <= 0) {
            return;
        }
        double scale = Math.min((double) w / tile.imgW, (double) h / tile.imgH);
        int dw = Math.max(1, (int) Math.round(tile.imgW * scale));
        int dh = Math.max(1, (int) Math.round(tile.imgH * scale));
        blitScaled(graphics, tile.id, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, tile.imgW, tile.imgH);
    }

    private void blitScaled(GuiGraphicsExtractor graphics, Identifier id, int x, int y, int w, int h, int texW, int texH) {
        try {
            if (blit12 == null) {
                for (Method method : graphics.getClass().getMethods()) {
                    if (method.getName().equals("blit") && method.getParameterCount() == 12) {
                        blit12 = method;
                        break;
                    }
                }
            }
            if (blit12 == null) {
                return;
            }
            Class<?>[] params = blit12.getParameterTypes();
            int[] numbers = {x, y, 0, 0, w, h, texW, texH, texW, texH};
            Object[] args = new Object[12];
            args[0] = RenderPipelines.GUI_TEXTURED;
            args[1] = id;
            for (int i = 0; i < numbers.length; i++) {
                args[2 + i] = params[2 + i] == float.class ? (Object) Float.valueOf(numbers[i]) : (Object) Integer.valueOf(numbers[i]);
            }
            blit12.invoke(graphics, args);
        } catch (Throwable error) {
            // nothing drawn this frame
        }
    }

    private static boolean isOver(int mouseX, int mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + 14 && mouseY >= y && mouseY < y + 14;
    }

    private void drawCopyIcon(GuiGraphicsExtractor graphics, int x, int y, boolean hover) {
        int bg = UiTheme.light() ? (hover ? 0xFFB9C2D6 : 0xFFD4DAE8) : (hover ? 0xFF46566B : 0xFF273345);
        int ic = UiTheme.light() ? (hover ? 0xFF1B2230 : 0xFF4A5568) : (hover ? 0xFFFFFFFF : 0xFFC4CBD6);
        graphics.fill(x, y, x + 14, y + 14, bg);
        graphics.fill(x + 5, y + 2, x + 11, y + 9, ic);
        graphics.fill(x + 6, y + 3, x + 10, y + 8, bg);
        graphics.fill(x + 3, y + 5, x + 9, y + 12, ic);
        graphics.fill(x + 4, y + 6, x + 8, y + 11, bg);
    }

    private void drawTrashIcon(GuiGraphicsExtractor graphics, int x, int y, boolean hover, boolean confirm) {
        int bg = confirm ? 0xFFC62828
            : UiTheme.light() ? (hover ? 0xFFB9C2D6 : 0xFFD4DAE8) : (hover ? 0xFF46566B : 0xFF273345);
        int ic = confirm ? 0xFFFFFFFF
            : UiTheme.light() ? (hover ? 0xFF1B2230 : 0xFF4A5568) : (hover ? 0xFFFFFFFF : 0xFFC4CBD6);
        graphics.fill(x, y, x + 14, y + 14, bg);
        graphics.fill(x + 3, y + 3, x + 11, y + 4, ic);
        graphics.fill(x + 5, y + 2, x + 9, y + 3, ic);
        graphics.fill(x + 4, y + 5, x + 10, y + 12, ic);
        graphics.fill(x + 5, y + 6, x + 9, y + 11, bg);
    }

    // ---------- input ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (viewing != null) {
                int viewerX = (int) event.x();
                int viewerY = (int) event.y();
                int viewerW = pw - 32;
                if (viewerX >= left && viewerX <= left + viewerW && viewerY >= top && viewerY <= bottom) {
                    closeViewer();
                    return true;
                }
                return super.mouseClicked(event, doubleClick);
            }
            int mx = (int) event.x();
            int my = (int) event.y();
            int totalRows = (files.size() + cols - 1) / cols;
            int viewportHeight = bottom - top;
            int maxScroll = Math.max(0, totalRows * rowH - GAP - viewportHeight);
            scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
            int first = Math.min(files.size(), (scrollOffset / rowH) * cols);
            int last = Math.min(files.size(), ((scrollOffset + viewportHeight + rowH - 1) / rowH) * cols);
            for (int index = first; index < last && mx >= left && mx < right && my >= top && my < bottom; index++) {
                Path path = files.get(index);
                int col = index % cols;
                int row = index / cols;
                int x = left + col * (tileW + GAP);
                int y = top + row * rowH - scrollOffset;
                int footerY = y + tileImgH;
                if (isOver(mx, my, x + tileW - 34, footerY + 2)) {
                    copyFile(path);
                    return true;
                }
                if (isOver(mx, my, x + tileW - 17, footerY + 2)) {
                    deleteFile(path);
                    return true;
                }
                if (mx >= x && mx < x + tileW && my >= y && my < y + tileImgH) {
                    viewing = path;
                    rebuildButtons();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (viewing == null && mouseX >= px && mouseX <= px + pw && mouseY >= top && mouseY <= bottom) {
            int totalRows = (files.size() + cols - 1) / cols;
            int viewportHeight = bottom - top;
            int maxScroll = Math.max(0, totalRows * rowH - GAP - viewportHeight);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.round(verticalAmount * 42.0)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void closeViewer() {
        viewing = null;
        rebuildButtons();
    }


    private void openEditor() {
        if (viewing == null) {
            return;
        }
        Tile tile = tiles.get(viewing);
        if (tile == null || !tile.ready || tile.id == null || tile.imgW <= 0 || tile.imgH <= 0) {
            showNotice("Скриншот ещё загружается");
            return;
        }
        minecraft.gui.setScreen(new ScreenshotEditorScreen(this, viewing, tile.id, tile.imgW, tile.imgH));
    }

    void editorSaved(Path output) {
        loadFileList();
        showNotice("Сохранено: " + output.getFileName());
    }
    void showNotice(String text) {
        notice = text;
        noticeUntil = System.currentTimeMillis() + 1800L;
    }

    private void copyFile(Path path) {
        Minecraft mc = Minecraft.getInstance();
        Thread worker = new Thread(() -> {
            boolean ok = ClipboardUtil.copyImageWithRetry(path, 10, 100L);
            mc.execute(() -> {
                if (ok) {
                    showNotice("\u0421\u043A\u0440\u0438\u043D\u0448\u043E\u0442 \u0441\u043A\u043E\u043F\u0438\u0440\u043E\u0432\u0430\u043D");
                } else {
                    showNotice("Не удалось скопировать изображение");
                }
            });
        }, "nicktab-copy");
        worker.setDaemon(true);
        worker.start();
    }

    private void deleteFile(Path path) {
        long now = System.currentTimeMillis();
        if (!path.equals(pendingDelete) || now > pendingDeleteUntil) {
            pendingDelete = path;
            pendingDeleteUntil = now + 3000L;
            showNotice("\u041D\u0430\u0436\u043C\u0438\u0442\u0435 \u043D\u0430 \u043A\u043E\u0440\u0437\u0438\u043D\u0443 \u0435\u0449\u0451 \u0440\u0430\u0437, \u0447\u0442\u043E\u0431\u044B \u0443\u0434\u0430\u043B\u0438\u0442\u044C");
            return;
        }
        pendingDelete = null;
        try {
            Files.deleteIfExists(path);
            Tile tile = tiles.remove(path);
            if (tile != null) {
                freeTile(tile);
            }
            files.remove(path);
            showNotice("\u0421\u043A\u0440\u0438\u043D\u0448\u043E\u0442 \u0443\u0434\u0430\u043B\u0451\u043D");
        } catch (IOException error) {
            showNotice("\u041D\u0435 \u0443\u0434\u0430\u043B\u043E\u0441\u044C \u0443\u0434\u0430\u043B\u0438\u0442\u044C \u0444\u0430\u0439\u043B");
        }
    }

    @Override
    public void onClose() {
        if (viewing != null) {
            closeViewer();
            return;
        }
        shutdown();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
