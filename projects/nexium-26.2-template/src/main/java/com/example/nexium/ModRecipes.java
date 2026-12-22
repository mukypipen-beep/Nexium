package com.example.nexium;

import com.example.nexium.recipe.NotebookPageRecipe;
import com.example.nexium.recipe.RoundPaperRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class ModRecipes {
    public static final RecipeSerializer<RoundPaperRecipe> ROUND_PAPER_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "round_paper"),
            new RecipeSerializer<>(RoundPaperRecipe.CODEC, RoundPaperRecipe.STREAM_CODEC)
    );
    public static final RecipeSerializer<NotebookPageRecipe> NOTEBOOK_PAGE_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "notebook_page"),
            new RecipeSerializer<>(NotebookPageRecipe.CODEC, NotebookPageRecipe.STREAM_CODEC)
    );

    private ModRecipes() {}

    public static void initialize() {
        RecipeSynchronization.synchronizeRecipeSerializer(ROUND_PAPER_SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(NOTEBOOK_PAGE_SERIALIZER);
    }
}
