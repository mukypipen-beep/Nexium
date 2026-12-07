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
    private int pageSize = 7;

    private final Screen parent;
    private int px, py, pw, ph;
    private int page;
    private int filter;
    private boolean oldestFirst;
    private boolean confirmClear;
    private EditBox searchBox;
    private List<PlayerRow> visibleRows = List.of();
    private int pageCount = 1;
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
        pw = Math.min(430, Math.max(280, width - 24));
        ph = Math.min(310, Math.max(210, height - 16));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        listTop = py + 88;
        listBottom = py + ph - 43;
        pageSize = Math.max(1, (listBottom - listTop - 4) / ROW_HEIGHT);
        searchWidth = Math.min(180, Math.max(60, pw - 250));

        searchBox = new EditBox(font, px + 14, py + 48, searchWidth, 18,
                Component.literal("Search journal"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.literal("Ник или причина"));
        searchBox.setResponder(value -> {
            page = 0;
            refreshRows();
        });
        addRenderableWidget(searchBox);
        refreshRows();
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
        pageCount = Math.max(1, (rows.size() + pageSize - 1) / pageSize);
        page = Math.max(0, Math.min(page, pageCount - 1));
        int from = Math.min(rows.size(), page * pageSize);
        int to = Math.min(rows.size(), from + pageSize);
        visibleRows = List.copyOf(rows.subList(from, to));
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
        page = 0;
        confirmClear = false;
        refreshRows();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX,
                                  int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA9000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX,
                                   int mouseY, float partialTick) {
        UiTheme.drawPanel(graphics, px, py, pw, ph);
        boolean shadow = !UiTheme.light();

        graphics.text(font, "NEXIUM", px + 16, py + 13, UiTheme.accent(), shadow);
        graphics.text(font, "/ Журнал наказаний",
                px + 16 + font.width("NEXIUM") + 6, py + 13, UiTheme.muted(), shadow);
        graphics.fill(px + 10, py + 34, px + pw - 10, py + 35, UiTheme.sep());

        int filterX = px + 14 + searchWidth + 8;
        int sortX = filterX + 86;
        graphics.text(font, "Фильтр: " + filterName(), filterX,
                py + 53, UiTheme.accent(), shadow);
        graphics.text(font, "Сорт.: " + (oldestFirst ? "старые" : "новые"),
                sortX, py + 53, UiTheme.muted(), shadow);

        UiTheme.drawCard(graphics, px + 12, listTop - 3, pw - 24,
                listBottom - listTop + 4, false);

        if (visibleRows.isEmpty()) {
            String emptyText = query().isEmpty()
                    ? "Записей не найдено" : "По запросу ничего не найдено";
            graphics.text(font, emptyText, px + 22, listTop + 10, UiTheme.muted(), shadow);
        } else {
            for (int i = 0; i < visibleRows.size(); i++) {
                PlayerRow row = visibleRows.get(i);
                int y = listTop + i * ROW_HEIGHT;
                boolean hovered = mouseX >= px + 16 && mouseX <= px + pw - 16
                        && mouseY >= y && mouseY < y + ROW_HEIGHT;
                if (hovered) graphics.fill(px + 16, y, px + pw - 16,
                        y + ROW_HEIGHT - 1, UiTheme.surfaceRaised());

                graphics.text(font, row.nick(), px + 22, y + 7,
                        UiTheme.text(), shadow);
                String info = row.punishments() + " · " + formatDate(row.latestTimestamp());
                graphics.text(font, info, px + pw - 22 - font.width(info),
                        y + 7, UiTheme.muted(), shadow);
                graphics.fill(px + 20, y + ROW_HEIGHT - 1,
                        px + pw - 20, y + ROW_HEIGHT, UiTheme.sep());
            }
        }

        String pageText = "Страница " + (page + 1) + " / " + pageCount
                + " · Игроков: " + filteredCount;
        graphics.text(font, pageText, px + 16, py + ph - 31, UiTheme.muted(), shadow);

        graphics.text(font, "Обновить", px + pw - 202, py + ph - 31,
                UiTheme.accent(), shadow);
        graphics.text(font, confirmClear ? "Подтвердить очистку" : "Очистить",
                px + pw - 126, py + ph - 31,
                confirmClear ? 0xFFFF7777 : UiTheme.muted(), shadow);

        graphics.text(font, "На главную", px + 16, py + ph - 14,
                UiTheme.text(), shadow);
        graphics.text(font, "‹", px + pw - 58, py + ph - 16,
                page > 0 ? UiTheme.text() : UiTheme.muted(), shadow);
        graphics.text(font, "›", px + pw - 28, py + ph - 16,
                page + 1 < pageCount ? UiTheme.text() : UiTheme.muted(), shadow);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0) {
            int filterX = px + 14 + searchWidth + 8;
            if (mouseY >= py + 43 && mouseY <= py + 65
                    && mouseX >= filterX && mouseX < filterX + 80) {
                filter = (filter + 1) % 4;
                page = 0;
                refreshRows();
                return true;
            }
            int sortX = filterX + 86;
            if (mouseY >= py + 43 && mouseY <= py + 65
                    && mouseX >= sortX && mouseX < sortX + 108) {
                oldestFirst = !oldestFirst;
                page = 0;
                refreshRows();
                return true;
            }
            if (mouseY >= listTop && mouseY < listTop + visibleRows.size() * ROW_HEIGHT
                    && mouseX >= px + 16 && mouseX <= px + pw - 16) {
                int index = (int) ((mouseY - listTop) / ROW_HEIGHT);
                if (index >= 0 && index < visibleRows.size()) {
                    minecraft.gui.setScreen(new PlayerDetailsScreen(this,
                            visibleRows.get(index).nick(), false));
                    return true;
                }
            }
            if (mouseY >= py + ph - 37 && mouseY <= py + ph - 20) {
                if (mouseX >= px + pw - 210 && mouseX < px + pw - 132) {
                    refreshFromDisk();
                    return true;
                }
                if (mouseX >= px + pw - 132 && mouseX < px + pw - 12) {
                    if (confirmClear) {
                        PunishLog.clear();
                        page = 0;
                        confirmClear = false;
                        refreshRows();
                    } else {
                        confirmClear = true;
                    }
                    return true;
                }
            }
            if (mouseY >= py + ph - 20 && mouseY <= py + ph
                    && mouseX >= px + 10 && mouseX < px + 110) {
                NexiumTabs.open(this, NexiumTabs.HOME);
                return true;
            }
            if (mouseY >= py + ph - 20 && mouseY <= py + ph
                    && mouseX >= px + pw - 70 && mouseX < px + pw - 40) {
                page = Math.max(0, page - 1);
                refreshRows();
                return true;
            }
            if (mouseY >= py + ph - 20 && mouseY <= py + ph
                    && mouseX >= px + pw - 40 && mouseX <= px + pw - 10) {
                page = Math.min(pageCount - 1, page + 1);
                refreshRows();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double horizontalAmount, double verticalAmount) {
        if (mouseX >= px + 8 && mouseX <= px + pw - 8
                && mouseY >= listTop && mouseY <= listBottom && pageCount > 1) {
            page = Math.max(0, Math.min(pageCount - 1,
                    page - (int) Math.signum(verticalAmount)));
            refreshRows();
            return true;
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