package com.example.nexium;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponentType;

public final class ModComponents {
    public static final DataComponentType<Integer> INK_AMOUNT = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "ink_amount"),
            DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 100)).build()
    );

    public static final DataComponentType<Integer> NOTEBOOK_PAGE_COUNT = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "notebook_page_count"),
            DataComponentType.<Integer>builder().persistent(Codec.intRange(1, 20)).build()
    );

    public static final DataComponentType<Integer> NOTEBOOK_CURRENT_PAGE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "notebook_current_page"),
            DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 19)).build()
    );

    public static final DataComponentType<String> NOTEBOOK_DRAWINGS = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "notebook_drawings"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );

    public static final DataComponentType<String> TORN_PAGE_DRAWING = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "torn_page_drawing"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );

    public static final DataComponentType<String> REFERENCE_SYMBOLS = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "reference_symbols"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );

    public static final DataComponentType<String> CUSTOM_SPELLS = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "custom_spells"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );

    private ModComponents() {}

    public static void initialize() {}
}
