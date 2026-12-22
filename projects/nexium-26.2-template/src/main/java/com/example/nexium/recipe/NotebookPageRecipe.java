package com.example.nexium.recipe;

import com.example.nexium.ModComponents;
import com.example.nexium.ModItems;
import com.example.nexium.ModRecipes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class NotebookPageRecipe extends CustomRecipe {
    public static final NotebookPageRecipe INSTANCE = new NotebookPageRecipe();
    public static final MapCodec<NotebookPageRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, NotebookPageRecipe> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    private NotebookPageRecipe() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean hasNotebook = false;
        boolean hasPaper = false;

        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(ModItems.NOTEBOOK) && !hasNotebook) {
                hasNotebook = true;
                if (stack.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1) >= 20) return false;
            } else if (stack.is(ModItems.ROUND_PAPER) && !hasPaper) {
                hasPaper = true;
            } else {
                return false;
            }
        }
        return hasNotebook && hasPaper;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        for (ItemStack stack : input.items()) {
            if (!stack.is(ModItems.NOTEBOOK)) continue;
            ItemStack result = stack.copy();
            int count = Math.max(1, Math.min(20,
                    result.getOrDefault(ModComponents.NOTEBOOK_PAGE_COUNT, 1)));
            if (count >= 20) return ItemStack.EMPTY;
            result.set(ModComponents.NOTEBOOK_PAGE_COUNT, count + 1);
            result.set(ModComponents.NOTEBOOK_CURRENT_PAGE, count);
            return result;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.NOTEBOOK_PAGE_SERIALIZER;
    }
}
