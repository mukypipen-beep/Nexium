package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ScreenshotEditorScreen extends Screen {
    private enum Tool {
        BRUSH, ARROW, RECTANGLE, HIGHLIGHT, ERASER
    }

    private static final int[] COLORS = {
        0xFFFF3333, 0xFF33CC66, 0xFFFFFF33, 0xFF3399FF, 0xFFFFFFFF, 0xFF000000
    };
    private static final String[] COLOR_NAMES = {
        "Красный", "Зелёный", "Жёлтый", "Синий", "Белый", "Чёрный"
    };
    private static final int[] SIZES = {2, 4, 7, 10};
    private static final double BRUSH_POINT_MIN_DISTANCE = 2.5;

    private static final class Point {
        final double x;
        final double y;

        Point(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    private static final class Mark {
        final Tool tool;
        final int color;
        final int size;
        final List<Point> points = new ArrayList<>();

        Mark(Tool tool, int color, int size) {
            this.tool = tool;
            this.color = color;
            this.size = size;
        }
    }

    private final Screen parent;
    private final Path source;
    private final Identifier texture;
    private final int imageWidth;
    private final int imageHeight;
    private final Path outputDirectory;
    private final boolean deleteSourceOnClose;
    private final List<Mark> marks = new ArrayList<>();

    private Tool tool = Tool.BRUSH;
    private int colorIndex;
    private int sizeIndex = 1;
    private boolean drawing;
    private Mark current;
    private int imageX;
    private int imageY;
    private int imageDrawWidth;
    private int imageDrawHeight;
    private int toolbarHeight = 24;
    private double scale = 1.0;
    private String status = "";

    private static Method blitMethod;

    public ScreenshotEditorScreen(Screen parent, Path source, Identifier texture, int imageWidth, int imageHeight) {
        this(parent, source, texture, imageWidth, imageHeight, source.getParent(), false);
    }

    public ScreenshotEditorScreen(Screen parent, Path source, Identifier texture, int imageWidth, int imageHeight,
                                  Path outputDirectory, boolean deleteSourceOnClose) {
        super(Component.literal("Nexium - Screenshot Editor"));
        this.parent = parent;
        this.source = source;
        this.texture = texture;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.outputDirectory = outputDirectory;
        this.deleteSourceOnClose = deleteSourceOnClose;
    }

    @Override
    protected void init() {
        clearWidgets();
        int panelWidth = 116;
        int x = width - panelWidth + 6;
        int y = 8;
        int buttonWidth = panelWidth - 12;
        int buttonHeight = 18;
        int gap = 3;

        addRenderableWidget(Button.builder(Component.literal("Кисть"), b -> setTool(Tool.BRUSH))
            .bounds(x, y, buttonWidth, buttonHeight).build());
        y += buttonHeight + gap;
        addRenderableWidget(Button.builder(Component.literal("Стрелка"), b -> setTool(Tool.ARROW))
            .bounds(x, y, buttonWidth, buttonHeight).build());
        y += buttonHeight + gap;
        addRenderableWidget(Button.builder(Component.literal("Рамка"), b -> setTool(Tool.RECTANGLE))
            .bounds(x, y, buttonWidth, buttonHeight).build());
        y += buttonHeight + gap;
        addRenderableWidget(Button.builder(Component.literal("Подсветка"), b -> setTool(Tool.HIGHLIGHT))
            .bounds(x, y, buttonWidth, buttonHeight).build());
        y += buttonHeight + gap;
        addRenderableWidget(Button.builder(Component.literal("Цвет"), b -> {
            colorIndex = (colorIndex + 1) % COLORS.length;
        }).bounds(x, y, buttonWidth, buttonHeight).build());
        y += buttonHeight + gap;
        addRenderableWidget(Button.builder(Component.literal("Толщина"), b -> {
            sizeIndex = (sizeIndex + 1) % SIZES.length;
        }).bounds(x, y, buttonWidth, buttonHeight).build());
        y += buttonHeight + gap;
        addRenderableWidget(Button.builder(Component.literal("Ластик"), b -> setTool(Tool.ERASER))
            .bounds(x, y, buttonWidth, buttonHeight).build());

        int bottomY = height - 44;
        addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> saveImage())
            .bounds(x, bottomY, buttonWidth, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> returnToParent())
            .bounds(x, bottomY + 22, buttonWidth, 18).build());

        updateImageBounds();
    }

    private void setTool(Tool next) {
        tool = next;
    }

    private void updateImageBounds() {
        int panelWidth = 116;
        int availableW = Math.max(1, width - panelWidth - 28);
        int imageTop = 14;
        int availableH = Math.max(1, height - imageTop - 28);
        scale = Math.min((double) availableW / imageWidth, (double) availableH / imageHeight);
        imageDrawWidth = Math.max(1, (int) Math.round(imageWidth * scale));
        imageDrawHeight = Math.max(1, (int) Math.round(imageHeight * scale));
        int canvasWidth = width - panelWidth;
        imageX = Math.max(8, (canvasWidth - imageDrawWidth) / 2);
        imageY = imageTop + (availableH - imageDrawHeight) / 2;
    }

    private Point toImagePoint(double mouseX, double mouseY) {
        double x = Math.max(0, Math.min(imageWidth - 1, (mouseX - imageX) / scale));
        double y = Math.max(0, Math.min(imageHeight - 1, (mouseY - imageY) / scale));
        return new Point(x, y);
    }

    private boolean insideImage(double x, double y) {
        return x >= imageX && x < imageX + imageDrawWidth
            && y >= imageY && y < imageY + imageDrawHeight;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x88000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateImageBounds();

        int panelX = width - 116;
        graphics.fill(panelX, 0, width, height, UiTheme.surface());
        UiTheme.drawDivider(graphics, panelX, 0, height);
        graphics.fill(imageX - 2, imageY - 2, imageX + imageDrawWidth + 2,
            imageY + imageDrawHeight + 2, UiTheme.sep());

        graphics.enableScissor(imageX, imageY, imageX + imageDrawWidth, imageY + imageDrawHeight);
        blitScaled(graphics, texture, imageX, imageY, imageDrawWidth, imageDrawHeight,
            imageWidth, imageHeight);

        for (Mark mark : marks) {
            drawMark(graphics, mark);
        }
        if (current != null) {
            drawMark(graphics, current);
        }
        graphics.disableScissor();

        String toolName = switch (tool) {
            case BRUSH -> "Кисть";
            case ARROW -> "Стрелка";
            case RECTANGLE -> "Рамка";
            case HIGHLIGHT -> "Подсветка";
            case ERASER -> "Ластик";
        };
        graphics.text(font, "Инструмент: " + toolName, panelX + 6, height - 70, UiTheme.text(), false);
        graphics.text(font, "Цвет: " + COLOR_NAMES[colorIndex], panelX + 6, height - 57, COLORS[colorIndex], false);
        graphics.text(font, "Размер: " + SIZES[sizeIndex] + " px", panelX + 6, height - 44, UiTheme.muted(), false);

        if (!status.isEmpty()) {
            graphics.text(font, status, 8, 8, UiTheme.accent(), false);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    private void drawMark(GuiGraphicsExtractor graphics, Mark mark) {
        if (mark.points.isEmpty()) {
            return;
        }

        int c = mark.color;
        int thickness = Math.max(1, (int) Math.round(mark.size * scale));

        if (mark.tool == Tool.HIGHLIGHT && mark.points.size() >= 2) {
            Point a = mark.points.get(0);
            Point b = mark.points.get(mark.points.size() - 1);
            int x1 = screenX(Math.min(a.x, b.x));
            int y1 = screenY(Math.min(a.y, b.y));
            int x2 = screenX(Math.max(a.x, b.x));
            int y2 = screenY(Math.max(a.y, b.y));
            graphics.fill(x1, y1, Math.max(x1 + 1, x2), Math.max(y1 + 1, y2),
                (c & 0x00FFFFFF) | 0x55000000);
            return;
        }

        if (mark.tool == Tool.RECTANGLE && mark.points.size() >= 2) {
            Point a = mark.points.get(0);
            Point b = mark.points.get(mark.points.size() - 1);
            int x1 = screenX(Math.min(a.x, b.x));
            int y1 = screenY(Math.min(a.y, b.y));
            int x2 = screenX(Math.max(a.x, b.x));
            int y2 = screenY(Math.max(a.y, b.y));
            drawLine(graphics, x1, y1, x2, y1, c, thickness);
            drawLine(graphics, x2, y1, x2, y2, c, thickness);
            drawLine(graphics, x2, y2, x1, y2, c, thickness);
            drawLine(graphics, x1, y2, x1, y1, c, thickness);
            return;
        }

        if (mark.tool == Tool.ARROW && mark.points.size() >= 2) {
            Point a = mark.points.get(0);
            Point b = mark.points.get(mark.points.size() - 1);
            int x1 = screenX(a.x);
            int y1 = screenY(a.y);
            int x2 = screenX(b.x);
            int y2 = screenY(b.y);
            drawArrow(graphics, x1, y1, x2, y2, c, thickness);
            return;
        }

        if (mark.tool == Tool.BRUSH) {
            if (mark.points.size() == 1) {
                Point p = mark.points.get(0);
                int x = screenX(p.x);
                int y = screenY(p.y);
                graphics.fill(x - thickness / 2, y - thickness / 2,
                    x + thickness / 2 + 1, y + thickness / 2 + 1, c);
            } else {
                for (int i = 1; i < mark.points.size(); i++) {
                    Point a = mark.points.get(i - 1);
                    Point b = mark.points.get(i);
                    drawLine(graphics, screenX(a.x), screenY(a.y),
                        screenX(b.x), screenY(b.y), c, thickness);
                }
            }
        }
    }

    private int screenX(double x) {
        return imageX + (int) Math.round(x * scale);
    }

    private int screenY(double y) {
        return imageY + (int) Math.round(y * scale);
    }

    private void drawLine(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int color, int thickness) {
        int dx = Math.abs(x2 - x1);
        int sx = x1 < x2 ? 1 : -1;
        int dy = -Math.abs(y2 - y1);
        int sy = y1 < y2 ? 1 : -1;
        int err = dx + dy;
        int radius = Math.max(0, thickness / 2);

        // Batch pixels on the same scanline into a single GUI fill operation.
        int runStartX = x1;
        int runY = y1;
        while (true) {
            if (x1 == x2 && y1 == y2) {
                graphics.fill(Math.min(runStartX, x1) - radius, runY - radius,
                    Math.max(runStartX, x1) + radius + 1, runY + radius + 1, color);
                break;
            }
            int e2 = 2 * err;
            int nextX = x1;
            int nextY = y1;
            if (e2 >= dy) {
                err += dy;
                nextX += sx;
            }
            if (e2 <= dx) {
                err += dx;
                nextY += sy;
            }
            if (nextY != runY) {
                graphics.fill(Math.min(runStartX, x1) - radius, runY - radius,
                    Math.max(runStartX, x1) + radius + 1, runY + radius + 1, color);
                runStartX = nextX;
                runY = nextY;
            }
            x1 = nextX;
            y1 = nextY;
        }
    }

    private void drawArrow(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int color, int thickness) {
        drawLine(graphics, x1, y1, x2, y2, color, thickness);
        double angle = Math.atan2(y2 - y1, x2 - x1);
        double length = Math.max(8, thickness * 3.5);
        double a1 = angle + Math.PI * 0.82;
        double a2 = angle - Math.PI * 0.82;
        int ax1 = (int) Math.round(x2 + Math.cos(a1) * length);
        int ay1 = (int) Math.round(y2 + Math.sin(a1) * length);
        int ax2 = (int) Math.round(x2 + Math.cos(a2) * length);
        int ay2 = (int) Math.round(y2 + Math.sin(a2) * length);
        drawLine(graphics, x2, y2, ax1, ay1, color, thickness);
        drawLine(graphics, x2, y2, ax2, ay2, color, thickness);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && insideImage(event.x(), event.y())) {
            if (tool == Tool.ERASER) {
                drawing = true;
                eraseAt(toImagePoint(event.x(), event.y()));
                return true;
            }
            drawing = true;
            current = new Mark(tool, COLORS[colorIndex], SIZES[sizeIndex]);
            current.points.add(toImagePoint(event.x(), event.y()));
            if (tool != Tool.BRUSH) {
                current.points.add(toImagePoint(event.x(), event.y()));
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (drawing && tool == Tool.ERASER) {
            if (insideImage(event.x(), event.y())) eraseAt(toImagePoint(event.x(), event.y()));
            return true;
        }
        if (drawing && current != null) {
            Point point = toImagePoint(event.x(), event.y());
            if (tool == Tool.BRUSH) {
                Point last = current.points.get(current.points.size() - 1);
                if (Math.hypot(point.x - last.x, point.y - last.y) >= BRUSH_POINT_MIN_DISTANCE) {
                    current.points.add(point);
                }
            } else {
                current.points.set(1, point);
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (drawing && tool == Tool.ERASER) {
            drawing = false;
            return true;
        }
        if (drawing && current != null) {
            if (tool != Tool.BRUSH) {
                current.points.set(1, toImagePoint(event.x(), event.y()));
            }
            marks.add(current);
            current = null;
            drawing = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void eraseAt(Point cursor) {
        double radius = Math.max(3.0, SIZES[sizeIndex] / 2.0);
        marks.removeIf(mark -> markTouches(mark, cursor, radius));
    }

    private boolean markTouches(Mark mark, Point cursor, double radius) {
        double threshold = radius + Math.max(1, mark.size / 2.0);
        if (mark.tool == Tool.HIGHLIGHT && mark.points.size() >= 2) {
            Point a = mark.points.get(0);
            Point b = mark.points.get(mark.points.size() - 1);
            return cursor.x >= Math.min(a.x, b.x) - radius
                && cursor.x <= Math.max(a.x, b.x) + radius
                && cursor.y >= Math.min(a.y, b.y) - radius
                && cursor.y <= Math.max(a.y, b.y) + radius;
        }
        if (mark.tool == Tool.RECTANGLE && mark.points.size() >= 2) {
            Point a = mark.points.get(0);
            Point b = mark.points.get(mark.points.size() - 1);
            double left = Math.min(a.x, b.x), right = Math.max(a.x, b.x);
            double top = Math.min(a.y, b.y), bottom = Math.max(a.y, b.y);
            return distanceToSegment(cursor, new Point(left, top), new Point(right, top)) <= threshold
                || distanceToSegment(cursor, new Point(right, top), new Point(right, bottom)) <= threshold
                || distanceToSegment(cursor, new Point(right, bottom), new Point(left, bottom)) <= threshold
                || distanceToSegment(cursor, new Point(left, bottom), new Point(left, top)) <= threshold;
        }
        if (mark.points.size() == 1) {
            Point p = mark.points.get(0);
            return Math.hypot(cursor.x - p.x, cursor.y - p.y) <= threshold;
        }
        for (int i = 1; i < mark.points.size(); i++) {
            if (distanceToSegment(cursor, mark.points.get(i - 1), mark.points.get(i)) <= threshold) return true;
        }
        return false;
    }

    private double distanceToSegment(Point p, Point a, Point b) {
        double dx = b.x - a.x, dy = b.y - a.y;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) return Math.hypot(p.x - a.x, p.y - a.y);
        double t = Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSquared));
        return Math.hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy));
    }

    private void saveImage() {
        BufferedImage original = null;
        try {
            original = ImageIO.read(source.toFile());
            if (original == null) {
                status = "Не удалось прочитать PNG";
                return;
            }

            BufferedImage result = new BufferedImage(
                original.getWidth(), original.getHeight(), BufferedImage.TYPE_INT_ARGB
            );
            Graphics2D g = result.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(original, 0, 0, null);

            for (Mark mark : marks) {
                drawMarkOnImage(g, mark);
            }
            g.dispose();

            Path output = uniqueOutputPath();
            if (!ImageIO.write(result, "png", output.toFile())) {
                status = "Не удалось сохранить PNG";
                return;
            }

            ((ScreenshotsScreen) parent).editorSaved(output);
            returnToParent();
        } catch (IOException error) {
            status = "Ошибка сохранения: " + error.getMessage();
        } finally {
            if (original != null) {
                original.flush();
            }
        }
    }

    private void drawMarkOnImage(Graphics2D g, Mark mark) {
        float stroke = Math.max(1.0f, (float) mark.size);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Color c = new Color(mark.color, true);

        if (mark.tool == Tool.HIGHLIGHT && mark.points.size() >= 2) {
            Point a = mark.points.get(0);
            Point b = mark.points.get(mark.points.size() - 1);
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 85));
            int x = (int) Math.round(Math.min(a.x, b.x));
            int y = (int) Math.round(Math.min(a.y, b.y));
            int w = Math.max(1, (int) Math.round(Math.abs(a.x - b.x)));
            int h = Math.max(1, (int) Math.round(Math.abs(a.y - b.y)));
            g.fillRect(x, y, w, h);
            return;
        }

        g.setColor(c);
        if (mark.tool == Tool.BRUSH) {
            if (mark.points.size() == 1) {
                Point p = mark.points.get(0);
                g.fillOval((int) p.x - mark.size / 2, (int) p.y - mark.size / 2,
                    mark.size, mark.size);
            } else {
                Path2D path = new Path2D.Double();
                Point first = mark.points.get(0);
                path.moveTo(first.x, first.y);
                for (int i = 1; i < mark.points.size(); i++) {
                    Point p = mark.points.get(i);
                    path.lineTo(p.x, p.y);
                }
                g.draw(path);
            }
            return;
        }

        if (mark.points.size() < 2) {
            return;
        }

        Point a = mark.points.get(0);
        Point b = mark.points.get(mark.points.size() - 1);
        int x1 = (int) Math.round(a.x);
        int y1 = (int) Math.round(a.y);
        int x2 = (int) Math.round(b.x);
        int y2 = (int) Math.round(b.y);

        if (mark.tool == Tool.RECTANGLE) {
            g.drawRect(Math.min(x1, x2), Math.min(y1, y2),
                Math.abs(x2 - x1), Math.abs(y2 - y1));
        } else if (mark.tool == Tool.ARROW) {
            g.drawLine(x1, y1, x2, y2);
            double angle = Math.atan2(y2 - y1, x2 - x1);
            double head = Math.max(10, mark.size * 4.0);
            double a1 = angle + Math.PI * 0.82;
            double a2 = angle - Math.PI * 0.82;
            g.drawLine(x2, y2, (int) (x2 + Math.cos(a1) * head), (int) (y2 + Math.sin(a1) * head));
            g.drawLine(x2, y2, (int) (x2 + Math.cos(a2) * head), (int) (y2 + Math.sin(a2) * head));
        }
    }

    private Path uniqueOutputPath() {
        String filename = source.getFileName().toString();
        int dot = filename.lastIndexOf('.');
        String base = dot >= 0 ? filename.substring(0, dot) : filename;
        Path directory = outputDirectory != null ? outputDirectory : source.getParent();
        Path candidate = directory.resolve(base + "_edited.png");
        int number = 2;
        while (Files.exists(candidate)) {
            candidate = directory.resolve(base + "_edited_" + number + ".png");
            number++;
        }
        return candidate;
    }

    private void blitScaled(GuiGraphicsExtractor graphics, Identifier id, int x, int y,
                            int w, int h, int texW, int texH) {
        try {
            if (blitMethod == null) {
                for (Method method : graphics.getClass().getMethods()) {
                    if (method.getName().equals("blit") && method.getParameterCount() == 12) {
                        blitMethod = method;
                        break;
                    }
                }
            }
            if (blitMethod == null) {
                return;
            }

            Class<?>[] params = blitMethod.getParameterTypes();
            int[] numbers = {x, y, 0, 0, w, h, texW, texH, texW, texH};
            Object[] args = new Object[12];
            args[0] = RenderPipelines.GUI_TEXTURED;
            args[1] = id;

            for (int i = 0; i < numbers.length; i++) {
                args[2 + i] = params[2 + i] == float.class
                    ? (Object) Float.valueOf(numbers[i])
                    : (Object) Integer.valueOf(numbers[i]);
            }

            blitMethod.invoke(graphics, args);
        } catch (Throwable error) {
            System.err.println("[Nexium] Screenshot editor texture render failed:");
            error.printStackTrace();
        }
    }

    private void returnToParent() {
        if (deleteSourceOnClose) {
            try {
                Files.deleteIfExists(source);
            } catch (IOException ignored) {
                // temporary blank canvas cleanup is best-effort
            }
        } else if (parent instanceof ScreenshotsScreen screenshots) {
            screenshots.editorSaved(source);
        }
        Minecraft.getInstance().gui.setScreen(parent);
    }

    @Override
    public void onClose() {
        returnToParent();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
