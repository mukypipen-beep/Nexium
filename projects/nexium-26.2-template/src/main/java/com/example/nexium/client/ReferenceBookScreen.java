package com.example.nexium.client;

import com.example.nexium.ModComponents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class ReferenceBookScreen extends Screen {
    private static final List<Entry> ENTRIES = List.of(
            new Entry("Основы магии", "Здесь будут собраны изученные символы и их описания."),
            new Entry("Стихии", "Огонь, вода, земля и ветер."),
            new Entry("Явления", "Свет, дым, песок, кристалл и другие эффекты."),
            new Entry("Движение", "Притяжение, левитация, рассеивание и направление."),
            new Entry("Защита", "Защитные и ограничивающие символы."),
            new Entry("Заклинания", "Изученные готовые заклинания."),
            new Entry("Кастомные", "Созданные и сохранённые тобой варианты.")
    );
    private final ItemStack book;
    private int page;

    public ReferenceBookScreen(ItemStack book) {
        super(Component.literal("Справочник символов"));
        this.book = book;
        this.page = Math.max(0, Math.min(ENTRIES.size() - 1,
                book.getOrDefault(ModComponents.NOTEBOOK_CURRENT_PAGE, 0)));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int cx = width / 2, cy = height / 2;
        int left = cx - 170, top = cy - 112;
        graphics.fill(0, 0, width, height, 0xB0201420);
        graphics.fill(left - 7, top - 7, cx + 177, cy + 119, 0xFF3C2630);
        graphics.fill(left, top, cx + 170, cy + 112, 0xFFB88A62);
        graphics.fill(left + 5, top + 5, cx + 165, cy + 107, 0xFFE9D8B7);
        graphics.fill(cx - 1, top + 7, cx + 2, cy + 105, 0xFF9B765D);
        graphics.text(font, "СПРАВОЧНИК СИМВОЛОВ", left + 18, top + 13, 0xFF553A36, false);
        Entry entry = ENTRIES.get(page);
        graphics.text(font, entry.title, left + 20, top + 38, 0xFF4D3430, false);
        graphics.fill(left + 18, top + 51, cx - 12, top + 52, 0xFFB18A69);
        graphics.text(font, entry.description, left + 20, top + 65, 0xFF59483D, false);
        graphics.text(font, "Изученные символы будут появляться здесь", left + 20, top + 84, 0xFF806C59, false);
        graphics.text(font, (page + 1) + " / " + ENTRIES.size(), cx - 12, cy + 91, 0xFF59483D, false);
        graphics.text(font, "<", left + 18, cy + 88, 0xFF4D3430, false);
        graphics.text(font, ">", cx + 145, cy + 88, 0xFF4D3430, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int cx = width / 2, cy = height / 2;
        if (event.button() == 0) {
            if (event.x() < cx - 115 && page > 0) { page--; return true; }
            if (event.x() > cx + 115 && page < ENTRIES.size() - 1) { page++; return true; }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        book.set(ModComponents.NOTEBOOK_CURRENT_PAGE, page);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return true; }

    private record Entry(String title, String description) {}
}
