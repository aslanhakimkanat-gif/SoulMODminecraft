package com.example.souldodge;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер -> клиент: начать мини-игру. */
public record StartPayload(int fightId) implements CustomPayload {
    public static final CustomPayload.Id<StartPayload> ID =
            new CustomPayload.Id<>(Identifier.of(SoulMod.MOD_ID, "start"));

    public static final PacketCodec<RegistryByteBuf, StartPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, StartPayload::fightId,
            StartPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
