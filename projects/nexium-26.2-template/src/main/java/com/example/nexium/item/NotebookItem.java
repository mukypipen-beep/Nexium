package com.example.nexium.item;

import com.example.nexium.client.NotebookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class NotebookItem extends Item {
    public NotebookItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) {
            Minecraft.getInstance().gui.setScreen(new NotebookScreen(player.getMainHandItem(), false));
        }
        return InteractionResult.SUCCESS;
    }
}
