package com.example.nexium;

import com.example.nexium.item.QuillItem;
import com.example.nexium.item.InkBottleItem;
import com.example.nexium.item.NotebookItem;
import com.example.nexium.item.TornPageItem;
import com.example.nexium.item.ReferenceBookItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.world.item.Item;

public final class ModItems {
    public static final Item QUILL = register("quill", QuillItem::new,
            new Item.Properties().stacksTo(1));
    public static final Item NOTEBOOK = register("round_notebook", NotebookItem::new,
            new Item.Properties().stacksTo(1)
                    .component(ModComponents.NOTEBOOK_PAGE_COUNT, 1)
                    .component(ModComponents.NOTEBOOK_CURRENT_PAGE, 0)
                    .component(ModComponents.NOTEBOOK_DRAWINGS, ""));
    public static final Item TORN_PAGE = register("torn_page", TornPageItem::new, new Item.Properties().stacksTo(1));
    public static final Item REFERENCE_BOOK = register("reference_book", ReferenceBookItem::new, new Item.Properties().stacksTo(1)
            .component(ModComponents.REFERENCE_SYMBOLS, ""));
    public static final Item SPELL_SCROLL = register("spell_scroll", Item::new, new Item.Properties().stacksTo(16));
    public static final Item INK_BOTTLE = register("blue_ink_bottle", InkBottleItem::new,
            new Item.Properties().stacksTo(16).component(ModComponents.INK_AMOUNT, 100));
    public static final Item ROUND_PAPER = register("round_paper", Item::new,
            new Item.Properties().stacksTo(64));


    private static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(
            BuiltInRegistries.CREATIVE_MODE_TAB.key(),
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "atelier_items")
    );
    private static final CreativeModeTab TAB = FabricCreativeModeTab.builder()
            .icon(() -> new ItemStack(NOTEBOOK))
            .title(Component.literal("Atelier"))
            .displayItems((parameters, output) -> {
                output.accept(QUILL);
                output.accept(NOTEBOOK);
                output.accept(INK_BOTTLE);
                output.accept(ROUND_PAPER);
                output.accept(TORN_PAGE);
                output.accept(REFERENCE_BOOK);
                output.accept(SPELL_SCROLL);
            })
            .build();

    private ModItems() {}

    private static Item register(String name, java.util.function.Function<Item.Properties, Item> factory,
                                 Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
                Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, name));
        Item item = factory.apply(properties.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void initialize() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, TAB);
    }
}
