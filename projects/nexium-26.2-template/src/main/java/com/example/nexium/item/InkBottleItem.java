package com.example.nexium.item;

import com.example.nexium.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipContext;
import net.minecraft.world.item.TooltipDisplay;
import net.minecraft.world.item.TooltipFlag;

import java.util.function.Consumer;

public final class InkBottleItem extends Item {
    public InkBottleItem(Properties properties) {
        super(properties);
    }

    private int amount(ItemStack stack) {
        return stack.getOrDefault(ModComponents.INK_AMOUNT, 100);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return amount(stack) < 100;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * amount(stack) / 100.0F);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x294A83;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> textConsumer, TooltipFlag type) {
        textConsumer.accept(Component.literal("Чернила: " + amount(stack) + "/100"));
    }
}
