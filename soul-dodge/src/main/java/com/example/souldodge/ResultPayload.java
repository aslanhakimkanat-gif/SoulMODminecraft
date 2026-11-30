package com.example.souldodge;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: результат мини-игры. healed: сколько собрано зелёных снарядов. */
public record ResultPayload(int fightId, boolean hit, int healed) implements CustomPayload {
    public static final CustomPayload.Id<ResultPayload> ID =
            new CustomPayload.Id<>(Identifier.of(SoulMod.MOD_ID, "result"));

    public static final PacketCodec<RegistryByteBuf, ResultPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, ResultPayload::fightId,
            PacketCodecs.BOOL, ResultPayload::hit,
            PacketCodecs.VAR_INT, ResultPayload::healed,
            ResultPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
