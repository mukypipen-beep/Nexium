package com.example.nexium.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import com.example.nexium.ModItems;
import com.example.nexium.ModRecipes;

public final class RoundPaperRecipe extends CustomRecipe {
    public static final RoundPaperRecipe INSTANCE = new RoundPaperRecipe();
    public static final MapCodec<RoundPaperRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, RoundPaperRecipe> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    private RoundPaperRecipe() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean hasPaper = false;
        boolean hasShears = false;

        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;

            if (stack.is(Items.PAPER) && !hasPaper) {
                hasPaper = true;
            } else if (stack.is(Items.SHEARS) && !hasShears) {
                hasShears = true;
            } else {
                return false;
            }
        }

        return hasPaper && hasShears;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return new ItemStack(ModItems.ROUND_PAPER);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);

        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.is(Items.SHEARS)) {
                remaining.set(slot, stack.copy());
            }
        }

        return remaining;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.ROUND_PAPER_SERIALIZER;
    }
}
