package com.example.nexium.network;

import com.example.nexium.NexiumMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NotebookUpdatePayload(
        String drawings,
        int pageCount,
        int currentPage,
        String inkAmounts
) implements CustomPacketPayload {
    public static final Type<NotebookUpdatePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "notebook_update")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, NotebookUpdatePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, NotebookUpdatePayload::drawings,
                    ByteBufCodecs.VAR_INT, NotebookUpdatePayload::pageCount,
                    ByteBufCodecs.VAR_INT, NotebookUpdatePayload::currentPage,
                    ByteBufCodecs.STRING_UTF8, NotebookUpdatePayload::inkAmounts,
                    NotebookUpdatePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
