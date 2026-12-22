package com.example.nexium.network;

import com.example.nexium.NexiumMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record TearPagePayload(String drawing) implements CustomPacketPayload {
    public static final Type<TearPagePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(NexiumMod.MOD_ID, "tear_page")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, TearPagePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, TearPagePayload::drawing, TearPagePayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
