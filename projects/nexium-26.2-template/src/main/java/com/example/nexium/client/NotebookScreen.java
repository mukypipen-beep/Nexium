package com.example.nexium.client;

import com.example.nexium.ModComponents;
import com.example.nexium.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class NotebookScreen extends Screen {
    private static final int INK_COLOR = 0xFF233F70;
    private final ItemStack notebook;
    private final List<List<List<Point>>> pages = new ArrayList<>();
    private int page;
    private boolean eraser;
    private boolean drawing;
    private boolean pageGesture;
    private double gestureStartY;
    private Point lastPoint;
    private int inkDistance;
    private final List<List<Point>> undo = new ArrayList<>();
    private final List<List<Point>> redo = new ArrayList<>();

    public NotebookScreen(ItemStack notebook) {
        super(Component.literal("Круглый блокнот"));
        this.notebook = notebook;
        int count = Math.max(1, Math.min(20, notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1)));
        this.page = Math.max(0, Math.min(count - 1, notebook.getOrDefault(ModComponents.NOTEBOOK_CURRENT_PAGE, 0)));
        loadPages(notebook.getOrDefault(ModComponents.NOTEBOOK_DRAWINGS, ""));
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

    @Override
    protected void init() {
        int left = width / 2 - 150;
        int top = height / 2 + 132;
        addRenderableWidget(Button.builder(Component.literal(eraser ? "Перо" : "Ластик"),
                button -> { eraser = !eraser; button.setMessage(Component.literal(eraser ? "Перо" : "Ластик")); })
                .bounds(left - 80, top, 72, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Очистить лист"), button -> {
            rememberPage();
            pages.get(page).clear();
            save();
        }).bounds(left, top, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("←"), button -> changePage(-1))
                .bounds(left + 108, top, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> changePage(1))
                .bounds(left + 132, top, 20, 20).build());
    }

    private void changePage(int direction) {
        int count = Math.max(1, Math.min(20, notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1)));
        page = Math.max(0, Math.min(count - 1, page + direction));
        save();
    }

    private void rememberPage() {
        if (!pages.get(page).isEmpty()) {
            List<Point> snapshot = new ArrayList<>();
            for (List<Point> stroke : pages.get(page)) snapshot.addAll(stroke);
            undo.add(snapshot);
            if (undo.size() > 30) undo.remove(0);
            redo.clear();
        }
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

    private boolean canDraw() {
        return minecraft != null && minecraft.player != null
                && minecraft.player.getMainHandItem().is(ModItems.QUILL)
                && minecraft.player.getOffhandItem().is(ModItems.NOTEBOOK)
                && findInkBottle() >= 0;
    }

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
        int units = inkDistance / 28;
        if (units <= 0 || minecraft == null || minecraft.player == null) return;
        int slot = findInkBottle();
        if (slot < 0) return;
        ItemStack bottle = minecraft.player.getInventory().getItem(slot);
        int amount = bottle.getOrDefault(ModComponents.INK_AMOUNT, 100);
        int used = Math.min(units, amount);
        bottle.set(ModComponents.INK_AMOUNT, amount - used);
        inkDistance -= used * 28;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            pageGesture = true;
            gestureStartY = mouseY;
            return true;
        }
        if (button == 0 && insidePaper(mouseX, mouseY) && canDraw()) {
            rememberPage();
            drawing = true;
            lastPoint = point(mouseX, mouseY);
            pages.get(page).add(new ArrayList<>(List.of(lastPoint)));
            inkDistance = 0;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 1 && pageGesture) {
            double delta = mouseY - gestureStartY;
            if (Math.abs(delta) > 35) {
                changePage(delta < 0 ? 1 : -1);
                gestureStartY = mouseY;
            }
            return true;
        }
        if (button == 0 && drawing && canDraw() && insidePaper(mouseX, mouseY)) {
            Point next = point(mouseX, mouseY);
            if (lastPoint != null) {
                int dx = next.x - lastPoint.x;
                int dy = next.y - lastPoint.y;
                int distance = (int) Math.sqrt(dx * dx + dy * dy);
                consumeInk(distance / 10);
            }
            if (eraser) {
                eraseNear(next);
            } else {
                List<Point> stroke = pages.get(page).get(pages.get(page).size() - 1);
                stroke.add(next);
            }
            lastPoint = next;
            save();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private void eraseNear(Point point) {
        for (List<Point> stroke : pages.get(page)) {
            stroke.removeIf(p -> Math.abs(p.x - point.x) < 28 && Math.abs(p.y - point.y) < 28);
        }
        pages.get(page).removeIf(List::isEmpty);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) { drawing = false; lastPoint = null; save(); return true; }
        if (button == 1) { pageGesture = false; return true; }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((modifiers & GLFW.MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_Z) {
            undoPage();
            return true;
        }
        if ((modifiers & GLFW.MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_Y) {
            redoPage();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void undoPage() {
        // Undo is deliberately scoped to the current page.
        if (!undo.isEmpty()) {
            pages.get(page).clear();
            List<Point> flat = undo.remove(undo.size() - 1);
            if (!flat.isEmpty()) pages.get(page).add(new ArrayList<>(flat));
            save();
        }
    }

    private void redoPage() {
        if (!redo.isEmpty()) {
            pages.get(page).clear();
            pages.get(page).add(new ArrayList<>(redo.remove(redo.size() - 1)));
            save();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int cx = width / 2;
        int cy = height / 2 - 8;
        graphics.fill(cx - 155, cy - 145, cx + 155, cy + 145, 0xFF473B30);
        graphics.fill(cx - 148, cy - 138, cx + 148, cy + 138, 0xFFBDA77C);
        graphics.fill(cx - 139, cy - 129, cx + 139, cy + 129, 0xFFE8D9B5);
        // Round the paper by clipping drawing points to a circular working area.
        for (List<Point> stroke : pages.get(page)) {
            for (int i = 1; i < stroke.size(); i++) {
                Point a = stroke.get(i - 1), b = stroke.get(i);
                int ax = cx - 126 + a.x * 252 / 1000;
                int ay = cy - 126 + a.y * 252 / 1000;
                int bx = cx - 126 + b.x * 252 / 1000;
                int by = cy - 126 + b.y * 252 / 1000;
                int steps = Math.max(1, Math.max(Math.abs(bx - ax), Math.abs(by - ay)));
                for (int s = 0; s <= steps; s++) {
                    int px = ax + (bx - ax) * s / steps;
                    int py = ay + (by - ay) * s / steps;
                    graphics.fill(px - 1, py - 1, px + 2, py + 2, INK_COLOR);
                }
            }
            if (stroke.size() == 1) {
                Point p = stroke.get(0);
                int px = cx - 126 + p.x * 252 / 1000;
                int py = cy - 126 + p.y * 252 / 1000;
                graphics.fill(px - 1, py - 1, px + 2, py + 2, INK_COLOR);
            }
        }
        int bottleSlot = findInkBottle();
        int ink = bottleSlot < 0 ? 0 : minecraft.player.getInventory().getItem(bottleSlot)
                .getOrDefault(ModComponents.INK_AMOUNT, 100);
        graphics.text(font, "Чернила: " + ink + "/100", cx + 48, cy - 132, 0xFF24334A, false);
        graphics.text(font, "Страница " + (page + 1) + "/" +
                notebook.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1), cx - 35, cy + 145, 0xFF30271D, false);
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private record Point(int x, int y) {}
}
