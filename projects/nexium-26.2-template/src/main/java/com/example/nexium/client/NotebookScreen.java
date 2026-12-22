package com.example.nexium.client;

import com.example.nexium.ModComponents;
import com.example.nexium.ModItems;
import com.example.nexium.network.NotebookUpdatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;


import java.util.ArrayList;
import java.util.List;

public final class NotebookScreen extends Screen {
    private static final int INK_COLOR = 0xFF233F70;
    private final ItemStack notebook;
    private final boolean editable;
    private final boolean tornPageView;
    private final List<List<List<Point>>> pages = new ArrayList<>();
    private int page;
    private boolean drawing;
    private boolean pageGesture;
    private boolean pageFlippedThisPress;
    private double gestureStartY;
    private int pageTurnTicks;
    private int pageTurnDirection = 1;
    private List<List<Point>> turningPageStrokes = List.of();
    private List<List<Point>> turningUnderlayStrokes = List.of();
    private static final int PAGE_TURN_DURATION = 24;
    private long notebookCursorHandle;
    private Point lastPoint;
    private static final int INK_DISTANCE_PER_UNIT = 280;
    private int inkDistance;
    private final List<List<String>> undo = new ArrayList<>();
    private final List<List<String>> redo = new ArrayList<>();

    public NotebookScreen(ItemStack notebook) { this(notebook, true, false); }

    public NotebookScreen(ItemStack notebook, boolean editable) { this(notebook, editable, false); }

    public NotebookScreen(ItemStack notebook, boolean editable, boolean tornPage) {
        super(Component.literal("Круглый блокнот"));
        this.notebook = notebook;
        this.editable = editable;
        this.tornPageView = tornPage;
        int count = Math.max(1, Math.min(20, notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1)));
        this.page = Math.max(0, Math.min(count - 1, notebook.getOrDefault(ModComponents.NOTEBOOK_CURRENT_PAGE, 0)));
        String storedDrawing = tornPage
                ? notebook.getOrDefault(ModComponents.TORN_PAGE_DRAWING, "") + "|" 
                : notebook.getOrDefault(ModComponents.NOTEBOOK_DRAWINGS, "");
        loadPages(storedDrawing);
        for (int i = 0; i < 20; i++) { undo.add(new ArrayList<>()); redo.add(new ArrayList<>()); }
    }

    private void loadPages(String raw) {
        String[] pageParts = raw.split("\\|", -1);
        for (int i = 0; i < 20; i++) {
            List<List<Point>> strokes = new ArrayList<>();
            if (i < pageParts.length && !pageParts[i].isBlank()) {
                for (String strokeText : pageParts[i].split(";")) {
                    List<Point> stroke = new ArrayList<>();
                    for (String pair : strokeText.split(",")) {
                        String[] xy = pair.split(":");
                        if (xy.length == 2) {
                            try { stroke.add(new Point(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]))); }
                            catch (NumberFormatException ignored) {}
                        }
                    }
                    if (!stroke.isEmpty()) strokes.add(stroke);
                }
            }
            pages.add(strokes);
        }
    }

    private void save() {
        if (!editable) return;
        StringBuilder out = new StringBuilder();
        for (int p = 0; p < 20; p++) {
            if (p > 0) out.append('|');
            List<List<Point>> strokes = pages.get(p);
            for (int s = 0; s < strokes.size(); s++) {
                if (s > 0) out.append(';');
                List<Point> stroke = strokes.get(s);
                for (int i = 0; i < stroke.size(); i++) {
                    if (i > 0) out.append(',');
                    Point point = stroke.get(i);
                    out.append(point.x).append(':').append(point.y);
                }
            }
        }
        notebook.set(ModComponents.NOTEBOOK_DRAWINGS, out.toString());
        notebook.set(ModComponents.NOTEBOOK_CURRENT_PAGE, page);
    }

    private void syncToServer() {
        if (minecraft == null || minecraft.player == null) return;

        Inventory inventory = minecraft.player.getInventory();
        StringBuilder inkAmounts = new StringBuilder();
        for (int slot = 0; slot < 9; slot++) {
            if (slot > 0) inkAmounts.append(',');
            ItemStack stack = inventory.getItem(slot);
            int amount = stack.is(ModItems.INK_BOTTLE)
                    ? stack.getOrDefault(ModComponents.INK_AMOUNT, 100)
                    : -1;
            inkAmounts.append(amount);
        }

        ClientPlayNetworking.send(new NotebookUpdatePayload(
                notebook.getOrDefault(ModComponents.NOTEBOOK_DRAWINGS, ""),
                notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1),
                page,
                inkAmounts.toString()
        ));
    }

    private void changePage(int direction) {
        int count = Math.max(1, Math.min(20, notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1)));
        int nextPage = Math.max(0, Math.min(count - 1, page + direction));
        if (nextPage != page) {
            if (direction < 0) {
                // Backward: reveal the destination page underneath while the
                // current page (the one being left) retreats from top to bottom.
                turningUnderlayStrokes = copyStrokes(pages.get(nextPage));
                turningPageStrokes = copyStrokes(pages.get(page));
            } else {
                // Forward keeps the existing bottom-to-top page-turn behavior.
                turningUnderlayStrokes = List.of();
                turningPageStrokes = copyStrokes(pages.get(page));
            }
            page = nextPage;
            pageTurnTicks = PAGE_TURN_DURATION;
            pageTurnDirection = Integer.signum(direction);
            save();
            syncToServer();
        }
    }


    private void tearCurrentPage() {
        if (!editable || minecraft == null || minecraft.player == null) return;
        int count = Math.max(1, Math.min(20, notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1)));
        String drawingData = encodePage(pages.get(page));
        ClientPlayNetworking.send(new com.example.nexium.network.TearPagePayload(drawingData));
        if (count > 1) {
            pages.remove(page);
            pages.add(new ArrayList<>());
            count--;
            if (page >= count) page = count - 1;
        } else {
            pages.set(0, new ArrayList<>());
            page = 0;
        }
        notebook.set(ModComponents.NOTEBOOK_PAGE_COUNT, count);
        save();
        syncToServer();
    }

    private List<List<Point>> copyStrokes(List<List<Point>> source) {
        List<List<Point>> copy = new ArrayList<>();
        for (List<Point> stroke : source) copy.add(new ArrayList<>(stroke));
        return copy;
    }

    private void drawStroke(GuiGraphicsExtractor graphics, List<Point> stroke, int cx, int cy, double[] foldEdgeAtX) {
        drawStroke(graphics, stroke, cx, cy, foldEdgeAtX, false);
    }

    private void drawStroke(GuiGraphicsExtractor graphics, List<Point> stroke, int cx, int cy, double[] foldEdgeAtX, boolean drawBelowFold) {
        if (stroke.size() == 1) {
            Point p = stroke.get(0);
            int px = cx - 126 + p.x * 252 / 1000;
            int py = cy - 126 + p.y * 252 / 1000;
            int column = Math.max(0, Math.min(252, px - (cx - 126)));
            if (foldEdgeAtX == null || (drawBelowFold ? py >= foldEdgeAtX[column] : py <= foldEdgeAtX[column])) graphics.fill(px - 1, py - 1, px + 2, py + 2, INK_COLOR);
            return;
        }
        for (int i = 1; i < stroke.size(); i++) {
            Point a = stroke.get(i - 1), b = stroke.get(i);
            int ax = cx - 126 + a.x * 252 / 1000, ay = cy - 126 + a.y * 252 / 1000;
            int bx = cx - 126 + b.x * 252 / 1000, by = cy - 126 + b.y * 252 / 1000;
            int steps = Math.max(1, Math.max(Math.abs(bx - ax), Math.abs(by - ay)));
            for (int n = 0; n <= steps; n += 2) {
                int px = ax + (bx - ax) * n / steps, py = ay + (by - ay) * n / steps;
                int column = Math.max(0, Math.min(252, px - (cx - 126)));
                if (foldEdgeAtX == null || (drawBelowFold ? py >= foldEdgeAtX[column] : py <= foldEdgeAtX[column])) graphics.fill(px - 1, py - 1, px + 2, py + 2, INK_COLOR);
            }
        }
    }

    private void drawTurningPage(GuiGraphicsExtractor graphics, int cx, int cy, float partialTick) {
        double progress = 1.0 - Math.max(0.0, pageTurnTicks - partialTick) / (double) PAGE_TURN_DURATION;
        progress = progress * progress * (3.0 - 2.0 * progress);
        int radius = 126;
        // Forward: the fold travels bottom-to-top. Backward: it travels top-to-bottom.
        // Keep the fold shallow: a broad curl reads as a tube instead of a sheet.
        double curl = Math.sin(progress * Math.PI) * 5.0;
        double[] foldEdgeAtX = new double[253];
        for (int x = -radius; x <= radius; x++) {
            double circleHeight = Math.sqrt(Math.max(0.0, radius * radius - x * x));
            double shape = 1.0 - (x * x) / (double)(radius * radius);
            double curvedEdge = pageTurnDirection > 0
                    ? radius - progress * radius * 2.0 - curl * shape
                    : -radius + progress * radius * 2.0 + curl * shape;
            double edgeY = Math.min(circleHeight, Math.max(-circleHeight, curvedEdge));
            foldEdgeAtX[x + radius] = cy + edgeY;
            int top = (int)Math.ceil(cy - circleHeight), bottom = (int)Math.floor(cy + circleHeight);
            int edge = (int)Math.floor(cy + edgeY);
            if (pageTurnDirection > 0) {
                if (edge >= top) {
                    graphics.fill(cx + x, top, cx + x + 1, edge + 1, 0xFFE8D9B5);
                    graphics.fill(cx + x, top, cx + x + 1, Math.min(edge + 1, top + 2), 0x30FFFFFF);
                }
            } else if (bottom >= edge) {
                // The old page remains below the moving fold and shrinks away.
                graphics.fill(cx + x, edge, cx + x + 1, bottom + 1, 0xFFE8D9B5);
                graphics.fill(cx + x, Math.max(edge, bottom - 2), cx + x + 1, bottom + 1, 0x30FFFFFF);
            }
        }
        for (List<Point> stroke : turningPageStrokes) {
            drawStroke(graphics, stroke, cx, cy, foldEdgeAtX, pageTurnDirection < 0);
        }
        for (int x = -radius; x <= radius; x++) {
            int edge = (int)Math.round(foldEdgeAtX[x + radius]);
            double shape = 1.0 - (x * x) / (double)(radius * radius);
            if (shape <= 0.0) continue;
            // A narrow shaded crease follows the sheet edge; no thick extrusion/tube.
            int shade = Math.max(1, (int)Math.round(2.0 + curl * 0.25 * shape));
            graphics.fill(cx + x, edge - 1, cx + x + 1, edge + shade, 0x704A3827);
            graphics.fill(cx + x, edge + shade, cx + x + 1, edge + shade + 1, 0xBFE0D0AD);
        }
    }

    private void drawTornSheet(GuiGraphicsExtractor graphics, int cx, int cy) {
        // A clean round sheet, matching the round-paper item rather than the notebook cover.
        for (int y = -126; y <= 126; y++) {
            int outer = (int) Math.sqrt(Math.max(0, 126 * 126 - y * y));
            int ring = (int) Math.sqrt(Math.max(0, 120 * 120 - y * y));
            int inner = (int) Math.sqrt(Math.max(0, 114 * 114 - y * y));
            graphics.fill(cx - outer, cy + y, cx + outer, cy + y + 1, 0xFF795B3B);
            graphics.fill(cx - ring, cy + y, cx + ring, cy + y + 1, 0xFFC49B64);
            graphics.fill(cx - inner, cy + y, cx + inner, cy + y + 1, 0xFFE8D9B5);
        }
    }

    private void drawBinding(GuiGraphicsExtractor graphics, int cx, int cy) {
        for (int y = -139; y <= -108; y++) {
            double circleHalfWidth = Math.sqrt(Math.max(0.0, 140.0 * 140.0 - y * y));
            int half = Math.max(0, (int)Math.floor(Math.min(82.0, circleHalfWidth - 2.0)));
            if (half <= 0) continue;
            int color = y < -134 ? 0xFF60402D : (y < -116 ? 0xFF805437 : 0xFF68452F);
            graphics.fill(cx - half, cy + y, cx + half, cy + y + 1, color);
            if (y >= -132 && y <= -113) graphics.fill(cx - half + 3, cy + y, cx + half - 3, cy + y + 1, 0xFF986A45);
        }
        for (int ringX : new int[]{cx - 34, cx + 34}) {
            graphics.fill(ringX - 7, cy - 148, ringX + 7, cy - 111, 0xFF493F32);
            graphics.fill(ringX - 5, cy - 146, ringX + 5, cy - 113, 0xFFC4B895);
            graphics.fill(ringX - 2, cy - 143, ringX + 2, cy - 119, 0xFF594A36);
            graphics.fill(ringX - 4, cy - 116, ringX + 4, cy - 111, 0xFFB3A17B);
        }
    }

    private String encodePage(List<List<Point>> strokes) {
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < strokes.size(); s++) {
            if (s > 0) out.append(';');
            List<Point> stroke = strokes.get(s);
            for (int i = 0; i < stroke.size(); i++) {
                if (i > 0) out.append(',');
                Point p = stroke.get(i);
                out.append(p.x).append(':').append(p.y);
            }
        }
        return out.toString();
    }

    private List<List<Point>> decodePage(String raw) {
        List<List<Point>> result = new ArrayList<>();
        if (raw.isBlank()) return result;
        for (String strokeText : raw.split(";")) {
            List<Point> stroke = new ArrayList<>();
            for (String pair : strokeText.split(",")) {
                String[] xy = pair.split(":");
                if (xy.length == 2) {
                    try { stroke.add(new Point(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]))); }
                    catch (NumberFormatException ignored) {}
                }
            }
            if (!stroke.isEmpty()) result.add(stroke);
        }
        return result;
    }

    private void rememberPage() {
        List<String> history = undo.get(page);
        history.add(encodePage(pages.get(page)));
        if (history.size() > 40) history.remove(0);
        redo.get(page).clear();
    }

    private int findInkBottle() {
        if (minecraft == null || minecraft.player == null) return -1;
        Inventory inventory = minecraft.player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.INK_BOTTLE) && stack.getOrDefault(ModComponents.INK_AMOUNT, 100) > 0) {
                return slot;
            }
        }
        return -1;
    }

    private boolean canEdit() {
        return editable && minecraft != null && minecraft.player != null
                && minecraft.player.getMainHandItem().is(ModItems.QUILL)
                && minecraft.player.getOffhandItem().is(ModItems.NOTEBOOK);
    }

    private boolean canDraw() { return canEdit() && findInkBottle() >= 0; }

    private boolean insidePaper(double x, double y) {
        double cx = width / 2.0;
        double cy = height / 2.0 - 8;
        double dx = (x - cx) / 126.0;
        double dy = (y - cy) / 126.0;
        return dx * dx + dy * dy <= 0.88;
    }

    private Point point(double x, double y) {
        int nx = (int) Math.round((x - (width / 2.0 - 126)) / 252.0 * 1000);
        int ny = (int) Math.round((y - (height / 2.0 - 134)) / 252.0 * 1000);
        return new Point(Math.max(0, Math.min(1000, nx)), Math.max(0, Math.min(1000, ny)));
    }

    private void consumeInk(int distance) {
        inkDistance += distance;
        int units = inkDistance / INK_DISTANCE_PER_UNIT;
        if (units <= 0 || minecraft == null || minecraft.player == null) return;
        int slot = findInkBottle();
        if (slot < 0) return;
        ItemStack bottle = minecraft.player.getInventory().getItem(slot);
        int amount = bottle.getOrDefault(ModComponents.INK_AMOUNT, 100);
        int used = Math.min(units, amount);
        bottle.set(ModComponents.INK_AMOUNT, amount - used);
        inkDistance -= used * INK_DISTANCE_PER_UNIT;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 2 && editable && (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0) {
            tearCurrentPage();
            return true;
        }
        if (button == 1) {
            pageGesture = true;
            pageFlippedThisPress = false;
            gestureStartY = mouseY;
            return true;
        }
        if (button == 0 && insidePaper(mouseX, mouseY) && canDraw()) {
            rememberPage();
            drawing = true;
            lastPoint = point(mouseX, mouseY);
            pages.get(page).add(new ArrayList<>(List.of(lastPoint)));
            inkDistance = 0;
            consumeInk(INK_DISTANCE_PER_UNIT);
            save();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 1 && pageGesture) {
            double delta = mouseY - gestureStartY;
            if (!pageFlippedThisPress && Math.abs(delta) > 35) {
                changePage(delta < 0 ? 1 : -1);
                pageFlippedThisPress = true;
            }
            return true;
        }
        if (button == 0 && drawing && canDraw() && insidePaper(mouseX, mouseY)) {
            Point next = point(mouseX, mouseY);
            if (lastPoint != null) {
                int dx = next.x - lastPoint.x;
                int dy = next.y - lastPoint.y;
                int distance = (int) Math.sqrt(dx * dx + dy * dy);
                consumeInk(distance);
            }
            List<Point> stroke = pages.get(page).get(pages.get(page).size() - 1);
            stroke.add(next);
            lastPoint = next;
            save();
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int button = event.button();
        if (button == 0) { drawing = false; lastPoint = null; save(); syncToServer(); return true; }
        if (button == 1) { pageGesture = false; pageFlippedThisPress = false; return true; }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (editable && event.hasControlDown() && event.input() == GLFW.GLFW_KEY_Z) {
            undoPage();
            return true;
        }
        if (editable && event.hasControlDown() && event.input() == GLFW.GLFW_KEY_Y) {
            redoPage();
            return true;
        }
        return super.keyPressed(event);
    }

    private void undoPage() {
        List<String> history = undo.get(page);
        if (!history.isEmpty()) {
            redo.get(page).add(encodePage(pages.get(page)));
            pages.set(page, decodePage(history.remove(history.size() - 1)));
            save();
            syncToServer();
        }
    }

    private void redoPage() {
        List<String> history = redo.get(page);
        if (!history.isEmpty()) {
            undo.get(page).add(encodePage(pages.get(page)));
            pages.set(page, decodePage(history.remove(history.size() - 1)));
            save();
            syncToServer();
        }
    }

    @Override
    protected void init() {
        super.init();
        if (minecraft != null) {
            // Keep the notebook on the normal system pointer instead of allowing
            // item/screen cursor styles to replace it while this screen is open.
            minecraft.getWindow().setAllowCursorChanges(false);
            notebookCursorHandle = GLFW.glfwCreateStandardCursor(GLFW.GLFW_ARROW_CURSOR);
            GLFW.glfwSetCursor(minecraft.getWindow().handle(), notebookCursorHandle);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (pageTurnTicks > 0) pageTurnTicks--;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int cx = width / 2;
        int cy = height / 2 - 8;
        if (tornPageView) {
            drawTornSheet(graphics, cx, cy);
            for (List<Point> stroke : pages.get(page)) drawStroke(graphics, stroke, cx, cy, null);
        } else {
            for (int y = -140; y <= 140; y++) {
                int outer = (int) Math.sqrt(Math.max(0, 140 * 140 - y * y));
                int inner = (int) Math.sqrt(Math.max(0, 133 * 133 - y * y));
                graphics.fill(cx - outer, cy + y, cx + outer, cy + y + 1, 0xFF594630);
                graphics.fill(cx - inner, cy + y, cx + inner, cy + y + 1, 0xFFBDA77C);
                int paper = (int) Math.sqrt(Math.max(0, 126 * 126 - y * y));
                graphics.fill(cx - paper, cy + y, cx + paper, cy + y + 1, 0xFFE8D9B5);
            }
            if (pageTurnTicks > 0 && pageTurnDirection < 0) {
                // The page being left remains visible until the descending
                // destination sheet physically covers it.
                for (List<Point> stroke : turningUnderlayStrokes) drawStroke(graphics, stroke, cx, cy, null);
            } else {
                for (List<Point> stroke : pages.get(page)) drawStroke(graphics, stroke, cx, cy, null);
            }
            if (pageTurnTicks > 0) {
                drawTurningPage(graphics, cx, cy, partialTick);
            } else {
                turningPageStrokes = List.of();
                turningUnderlayStrokes = List.of();
            }
            drawBinding(graphics, cx, cy);
            graphics.text(font, "Страница " + (page + 1) + "/" +
                    notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1), cx - 35, cy + 112, 0xFF30271D, false);
        }
    }

    @Override
    public void onClose() {
        if (editable) { save(); syncToServer(); }
        if (minecraft != null) {
            GLFW.glfwSetCursor(minecraft.getWindow().handle(), 0L);
            if (notebookCursorHandle != 0L) {
                GLFW.glfwDestroyCursor(notebookCursorHandle);
                notebookCursorHandle = 0L;
            }
            minecraft.getWindow().setAllowCursorChanges(true);
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private record Point(int x, int y) {}
}
