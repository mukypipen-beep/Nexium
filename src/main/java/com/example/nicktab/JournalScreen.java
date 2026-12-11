package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class JournalScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private final Screen parent;
    private int px, py, pw, ph;
    private int scrollOffset;
    private int contentHeight;
    private int scrollbarX;
    private int filter;
    private boolean oldestFirst;
    private boolean confirmClear;
    private EditBox searchBox;
    private List<PlayerRow> visibleRows = List.of();
    private int filteredCount;
    private int searchWidth;
    private int listTop;
    private int listBottom;

    private record PlayerRow(String nick, int punishments, long latestTimestamp) {}

    public JournalScreen(Screen parent) {
        super(Component.literal("Nexium - Journal"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(300, Math.max(280, width - 24));
        ph = Math.min(210, Math.max(1, height - 20));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        listTop = py + 54;
        listBottom = py + ph - 30;
        scrollbarX = px + pw - 22;
        searchWidth = 92;

        searchBox = new EditBox(font, px + 14, py + 26, searchWidth, 18,
                Component.literal("Search journal"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.literal("Ник или причина"));
        searchBox.setResponder(value -> {
            scrollOffset = 0;
            refreshRows();
        });
        addRenderableWidget(searchBox);
        refreshRows();
    }

    private int filterX() {
        return px + 14 + searchWidth + 8;
    }

    private int sortX() {
        return filterX() + font.width("Фильтр: " + filterName()) + 7;
    }

    private String query() {
        return searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
    }

    private boolean matchesFilter(PunishLog.Punishment event) {
        return switch (filter) {
            case 1 -> event.isBan();
            case 2 -> event.isMute();
            case 3 -> !event.isBan() && !event.isMute();
            default -> true;
        };
    }

    private void refreshRows() {
        String q = query();
        List<PlayerRow> rows = new ArrayList<>();

        for (String nick : PunishLog.recent()) {
            List<PunishLog.Punishment> events = PunishLog.punishmentsFor(nick);
            int count = 0;
            long latest = 0L;
            boolean queryMatch = q.isEmpty() || nick.toLowerCase(Locale.ROOT).contains(q);

            for (PunishLog.Punishment event : events) {
                if (!matchesFilter(event)) continue;
                if (!queryMatch && ((event.reason != null
                        && event.reason.toLowerCase(Locale.ROOT).contains(q))
                        || event.command.toLowerCase(Locale.ROOT).contains(q))) {
                    queryMatch = true;
                }
                count++;
                latest = Math.max(latest, event.timestamp);
            }

            if (count > 0 && queryMatch) rows.add(new PlayerRow(nick, count, latest));
        }

        Comparator<PlayerRow> comparator = Comparator.comparingLong(PlayerRow::latestTimestamp);
        if (!oldestFirst) comparator = comparator.reversed();
        rows.sort(comparator.thenComparing(row -> row.nick().toLowerCase(Locale.ROOT)));

        filteredCount = rows.size();
        contentHeight = rows.size() * ROW_HEIGHT;
        int viewportHeight = Math.max(0, listBottom - listTop);
        int maxScroll = Math.max(0, contentHeight - viewportHeight);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
        visibleRows = List.copyOf(rows);
    }

    private String filterName() {
        return switch (filter) {
            case 1 -> "БАНЫ";
            case 2 -> "МУТЫ";
            case 3 -> "ДРУГОЕ";
            default -> "ВСЁ";
        };
    }

    private String formatDate(long timestamp) {
        if (timestamp <= 0L) return "—";
        return java.time.format.DateTimeFormatter.ofPattern("dd.MM.yy HH:mm")
                .withZone(java.time.ZoneId.systemDefault())
                .format(java.time.Instant.ofEpochMilli(timestamp));
    }

    private void refreshFromDisk() {
        PunishLog.reloadFromDisk();
        scrollOffset = 0;
        confirmClear = false;
        refreshRows();
    }


    private void drawJournalFrame(GuiGraphicsExtractor graphics) {
        int right = px + pw;
        int bottom = py + ph;
        boolean light = UiTheme.light();
        int outline = UiTheme.blend(ModSettings.getFrameColor(),
                light ? 0xFFD9E0EA : 0xFF344153, 0.78f);
        int panel = light ? 0xFFF8FAFD : 0xFF151D28;
        int header = light ? 0xFFFFFFFF : 0xFF1B2634;
        int headerBottom = py + 20;

        graphics.fill(px - 5, py - 5, right + 5, bottom + 5,
                light ? 0x16000000 : 0x52000000);
        graphics.fill(px, py, right, bottom, panel);
        graphics.fill(px, py, right, headerBottom, header);
        graphics.fill(px, py, right, py + 1, outline);
        graphics.fill(px, py, px + 1, bottom, outline);
        graphics.fill(right - 1, py, right, bottom, outline);
        graphics.fill(px, bottom - 1, right, bottom, outline);
        graphics.fill(px, py, px + 3, headerBottom, UiTheme.accent());
        graphics.fill(px + 1, headerBottom - 1, right - 1, headerBottom, outline);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX,
                                  int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x88000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX,
                                   int mouseY, float partialTick) {
        drawJournalFrame(graphics);
        boolean shadow = !UiTheme.light();

        String brand = "NEXIUM";
        String section = "/ Журнал наказаний";
        int titleWidth = font.width(brand) + 6 + font.width(section);
        int titleX = px + (pw - titleWidth) / 2;
        int titleY = py + (20 - font.lineHeight) / 2;
        graphics.text(font, brand, titleX, titleY, UiTheme.accent(), shadow);
        graphics.text(font, section, titleX + font.width(brand) + 6,
                titleY, UiTheme.muted(), shadow);
        

        graphics.text(font, "Фильтр: " + filterName(), filterX(),
                py + 32, UiTheme.accent(), shadow);
        graphics.text(font, "Сорт.: " + (oldestFirst ? "старые" : "новые"),
                sortX(), py + 32, UiTheme.muted(), shadow);

        UiTheme.drawCard(graphics, px + 12, listTop - 3, pw - 24,
                listBottom - listTop + 4, false);

        if (visibleRows.isEmpty()) {
            String emptyText = query().isEmpty()
                    ? "Записей не найдено" : "По запросу ничего не найдено";
            graphics.text(font, emptyText, px + 22, listTop + 10, UiTheme.muted(), shadow);
        } else {
            int viewportHeight = Math.max(0, listBottom - listTop);
            int first = Math.max(0, scrollOffset / ROW_HEIGHT);
            int last = Math.min(visibleRows.size(),
                    (scrollOffset + viewportHeight + ROW_HEIGHT - 1) / ROW_HEIGHT);
            int rowLeft = px + 16;
            int rowRight = scrollbarX - 7;
            graphics.enableScissor(rowLeft, listTop, rowRight, listBottom);
            for (int i = first; i < last; i++) {
                int y = listTop + i * ROW_HEIGHT - scrollOffset;
                boolean hovered = mouseX >= rowLeft && mouseX < rowRight
                        && mouseY >= y && mouseY < y + ROW_HEIGHT;
                if (hovered) graphics.fill(rowLeft, y, rowRight,
                        y + ROW_HEIGHT - 1, UiTheme.surfaceRaised());
                graphics.fill(rowLeft + 4, y + ROW_HEIGHT - 1,
                        rowRight - 2, y + ROW_HEIGHT, UiTheme.sep());
            }
            graphics.disableScissor();

            // Draw text in separate clipped passes. This avoids nested scissor regions
            // and keeps long nicknames from colliding with the date/count column.
            for (int i = first; i < last; i++) {
                PlayerRow row = visibleRows.get(i);
                int y = listTop + i * ROW_HEIGHT - scrollOffset;
                String info = row.punishments() + " · " + formatDate(row.latestTimestamp());
                int infoWidth = font.width(info);
                int infoX = rowRight - 5 - infoWidth;
                int nickX = px + 22;

                graphics.enableScissor(nickX, listTop, Math.max(nickX, infoX - 8), listBottom);
                graphics.text(font, row.nick(), nickX, y + 7, UiTheme.text(), shadow);
                graphics.disableScissor();

                graphics.enableScissor(Math.max(rowLeft + 72, infoX), listTop,
                        rowRight - 4, listBottom);
                graphics.text(font, info, infoX, y + 7, UiTheme.muted(), shadow);
                graphics.disableScissor();
            }

            if (contentHeight > viewportHeight && viewportHeight > 0) {
                int thumbHeight = Math.max(18, viewportHeight * viewportHeight / contentHeight);
                int maxScroll = contentHeight - viewportHeight;
                int thumbTravel = viewportHeight - thumbHeight;
                int thumbY = listTop + (maxScroll == 0 ? 0
                        : thumbTravel * scrollOffset / maxScroll);
                graphics.fill(scrollbarX, listTop, scrollbarX + 3, listBottom, UiTheme.sep());
                graphics.fill(scrollbarX, thumbY, scrollbarX + 3,
                        thumbY + thumbHeight, UiTheme.accent());
            }
        }

        graphics.text(font, "Записей: " + filteredCount,
                px + 16, py + ph - 15, UiTheme.muted(), shadow);

        graphics.text(font, "Обновить", px + pw - 112, py + ph - 15,
                UiTheme.accent(), shadow);
        graphics.text(font, confirmClear ? "Подтвердить" : "Очистить",
                px + pw - 58, py + ph - 15,
                confirmClear ? 0xFFFF7777 : UiTheme.muted(), shadow);


        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        ScreenTransition.draw(graphics, width, height);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0) {
            if (mouseY >= py + 42 && mouseY <= py + 62
                    && mouseX >= filterX() && mouseX < filterX() + font.width("Фильтр: ДРУГОЕ") + 4) {
                filter = (filter + 1) % 4;
                scrollOffset = 0;
                refreshRows();
                return true;
            }
            if (mouseY >= py + 42 && mouseY <= py + 62
                    && mouseX >= sortX() && mouseX < sortX() + font.width("Сорт.: старые") + 4) {
                oldestFirst = !oldestFirst;
                scrollOffset = 0;
                refreshRows();
                return true;
            }
            if (mouseY >= listTop && mouseY < listBottom
                    && mouseX >= scrollbarX - 4 && mouseX <= scrollbarX + 7) {
                int viewportHeight = Math.max(0, listBottom - listTop);
                int maxScroll = Math.max(0, contentHeight - viewportHeight);
                if (maxScroll > 0) {
                    double ratio = (mouseY - listTop) / (double) viewportHeight;
                    scrollOffset = (int) Math.round(maxScroll * ratio);
                    refreshRows();
                }
                return true;
            }
            if (mouseY >= listTop && mouseY < listBottom
                    && mouseX >= px + 16 && mouseX < scrollbarX - 7) {
                int index = (int) ((mouseY - listTop + scrollOffset) / ROW_HEIGHT);
                if (index >= 0 && index < visibleRows.size()) {
                    minecraft.gui.setScreen(new PlayerDetailsScreen(this,
                            visibleRows.get(index).nick(), false));
                    return true;
                }
            }
            if (mouseY >= py + ph - 21 && mouseY <= py + ph - 4) {
                if (mouseX >= px + pw - 118 && mouseX < px + pw - 64) {
                    refreshFromDisk();
                    return true;
                }
                if (mouseX >= px + pw - 64 && mouseX < px + pw - 8) {
                    if (confirmClear) {
                        PunishLog.clear();
                        scrollOffset = 0;
                        confirmClear = false;
                        refreshRows();
                    } else {
                        confirmClear = true;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double horizontalAmount, double verticalAmount) {
        if (mouseX >= px + 8 && mouseX <= px + pw - 8
                && mouseY >= listTop && mouseY < listBottom) {
            int viewportHeight = Math.max(0, listBottom - listTop);
            int maxScroll = Math.max(0, contentHeight - viewportHeight);
            if (maxScroll > 0) {
                int delta = (int) Math.round(verticalAmount * ROW_HEIGHT * 2.0);
                if (delta == 0) delta = (int) Math.signum(verticalAmount);
                scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - delta));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}