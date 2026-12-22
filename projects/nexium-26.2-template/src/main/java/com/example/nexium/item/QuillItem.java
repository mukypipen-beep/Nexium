package com.example.nexium.item;

import com.example.nexium.ModItems;
import com.example.nexium.client.NotebookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class QuillItem extends Item {
    public QuillItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // Only a right-click with the quill in the main hand is a notebook command.
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        // Consume the interaction even when the notebook is missing, so no other
        // right-click action is accidentally triggered by the quill.
        if (!player.getOffhandItem().is(ModItems.NOTEBOOK)) {
            return InteractionResult.SUCCESS;
        }

        if (level.isClientSide()) {
            Minecraft.getInstance().gui.setScreen(new NotebookScreen(player.getOffhandItem()));
        }
        return InteractionResult.SUCCESS;
    }
}
