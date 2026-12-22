package com.example.nexium;

import com.example.nexium.network.NotebookUpdatePayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class NotebookNetworking {
    private NotebookNetworking() {}

    public static void initialize() {
        PayloadTypeRegistry.serverboundPlay().register(
                com.example.nexium.network.TearPagePayload.TYPE,
                com.example.nexium.network.TearPagePayload.CODEC
        );
        ServerPlayNetworking.registerGlobalReceiver(
                com.example.nexium.network.TearPagePayload.TYPE,
                (payload, context) -> {
                    ServerPlayer player = context.player();
                    if (!player.getOffhandItem().is(ModItems.NOTEBOOK) || payload.drawing().length() > 32767) return;
                    ItemStack torn = new ItemStack(ModItems.TORN_PAGE);
                    torn.set(ModComponents.TORN_PAGE_DRAWING, payload.drawing());
                    if (!player.getInventory().add(torn)) player.drop(torn, false);
                }
        );

        PayloadTypeRegistry.serverboundPlay().register(
                NotebookUpdatePayload.TYPE,
                NotebookUpdatePayload.CODEC
        );

        ServerPlayNetworking.registerGlobalReceiver(
                NotebookUpdatePayload.TYPE,
                (payload, context) -> applyUpdate(context.player(), payload)
        );
    }

    private static void applyUpdate(ServerPlayer player, NotebookUpdatePayload payload) {
        ItemStack notebook = player.getOffhandItem();
        if (!notebook.is(ModItems.NOTEBOOK)) return;

        if (payload.drawings().length() > 32767) return;
        if (payload.pageCount() < 1 || payload.pageCount() > 20) return;
        if (payload.currentPage() < 0 || payload.currentPage() >= payload.pageCount()) return;

        notebook.set(ModComponents.NOTEBOOK_DRAWINGS, payload.drawings());
        notebook.set(ModComponents.NOTEBOOK_PAGE_COUNT, payload.pageCount());
        notebook.set(ModComponents.NOTEBOOK_CURRENT_PAGE, payload.currentPage());

        String[] amounts = payload.inkAmounts().split(",", -1);
        if (amounts.length == 9) {
            for (int slot = 0; slot < 9; slot++) {
                ItemStack bottle = player.getInventory().getItem(slot);
                if (!bottle.is(ModItems.INK_BOTTLE)) continue;

                try {
                    int requestedAmount = Integer.parseInt(amounts[slot]);
                    int currentAmount = bottle.getOrDefault(ModComponents.INK_AMOUNT, 100);
                    if (requestedAmount >= 0 && requestedAmount <= currentAmount) {
                        bottle.set(ModComponents.INK_AMOUNT, requestedAmount);
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed values for this slot.
                }
            }
        }

        player.getInventory().setChanged();
    }
}
