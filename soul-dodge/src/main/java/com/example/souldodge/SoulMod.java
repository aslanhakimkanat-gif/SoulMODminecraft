package com.example.souldodge;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.Difficulty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SoulMod implements ModInitializer {
    public static final String MOD_ID = "souldodge";

    private static final int TIMEOUT_TICKS = 300; // нет ответа 15 секунд = попадание
    private static final int GRACE_TICKS = 30;    // передышка после мини-игры

    private record Fight(int id, ServerPlayerEntity player, DamageSource source, float amount, int deadline) {}

    private final Map<UUID, Fight> fights = new HashMap<>();
    private final Map<UUID, Integer> graceUntil = new HashMap<>();
    private final Set<UUID> applying = new HashSet<>();
    private int nextId;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(StartPayload.ID, StartPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ResultPayload.ID, ResultPayload.CODEC);

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(this::allowDamage);

        ServerPlayNetworking.registerGlobalReceiver(ResultPayload.ID, (payload, context) -> {
            Fight fight = fights.get(context.player().getUuid());
            if (fight != null && fight.id() == payload.fightId()) {
                // Зелёные снаряды лечат: не больше MAX_HEAL единиц за бой.
                int healed = Math.max(0, Math.min(SoulGame.MAX_HEAL, payload.healed()));
                if (healed > 0 && context.player().isAlive()) {
                    context.player().heal(healed);
                }
                finish(fight, payload.hit(), context.player().getServer());
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Fight fight : new ArrayList<>(fights.values())) {
                if (!fight.player().isAlive() || fight.player().isRemoved()) {
                    fights.remove(fight.player().getUuid());
                } else if (server.getTicks() >= fight.deadline()) {
                    finish(fight, true, server);
                }
            }
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            fights.clear();
            graceUntil.clear();
            applying.clear();
        });
    }

    /** false = урон отменяется. */
    private boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity player) || !(source.getAttacker() instanceof MobEntity)
                || amount <= 0 || applying.contains(player.getUuid())
                || !ServerPlayNetworking.canSend(player, StartPayload.ID)) {
            return true;
        }

        UUID uuid = player.getUuid();
        int now = player.getServer().getTicks();
        if (fights.containsKey(uuid) || now < graceUntil.getOrDefault(uuid, 0)) {
            return false;
        }

        Fight fight = new Fight(++nextId, player, source, amount, now + TIMEOUT_TICKS);
        fights.put(uuid, fight);
        ServerPlayNetworking.send(player, new StartPayload(fight.id()));
        return false;
    }

    private void finish(Fight fight, boolean hit, MinecraftServer server) {
        ServerPlayerEntity player = fight.player();
        UUID uuid = player.getUuid();
        fights.remove(uuid);
        graceUntil.put(uuid, server.getTicks() + GRACE_TICKS);

        if (hit && player.isAlive()) {
            applying.add(uuid);
            try {
                player.damage(fight.source(), unscale(player, fight.source(), fight.amount()));
            } finally {
                applying.remove(uuid);
            }
        }
    }

    /** Событие получает урон уже с учётом сложности, а damage() учтёт её ещё раз. */
    private static float unscale(ServerPlayerEntity player, DamageSource source, float amount) {
        if (!source.isScaledWithDifficulty()) {
            return amount;
        }
        Difficulty difficulty = player.getWorld().getDifficulty();
        if (difficulty == Difficulty.HARD) {
            return amount / 1.5f;
        }
        if (difficulty == Difficulty.EASY && amount > 2f) {
            return (amount - 1f) * 2f;
        }
        return amount;
    }
}
