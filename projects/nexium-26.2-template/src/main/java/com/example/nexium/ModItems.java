package com.example.nexium;

import com.example.nexium.item.QuillItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class ModItems {
    public static final Item QUILL = register("quill", QuillItem::new,
            new Item.Properties().stacksTo(1));
    public static final Item NOTEBOOK = register("round_notebook", Item::new,
            new Item.Properties().stacksTo(1)
                    .component(ModComponents.NOTEBOOK_PAGE_COUNT, 1)
                    .component(ModComponents.NOTEBOOK_CURRENT_PAGE, 0)
                    .component(ModComponents.NOTEBOOK_DRAWINGS, ""));
    public static final Item INK_BOTTLE = register("blue_ink_bottle", Item::new,
            new Item.Properties().stacksTo(16).component(ModComponents.INK_AMOUNT, 100));
    public static final Item ROUND_PAPER = register("round_paper", Item::new,
            new Item.Properties().stacksTo(64));

    private ModItems() {}

    private static Item register(String name, java.util.function.Function<Item.Properties, Item> factory,
                                 Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
                Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, name));
        Item item = factory.apply(properties.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            entries.accept(QUILL);
            entries.accept(NOTEBOOK);
            entries.accept(INK_BOTTLE);
            entries.accept(ROUND_PAPER);
        });
    }
}
