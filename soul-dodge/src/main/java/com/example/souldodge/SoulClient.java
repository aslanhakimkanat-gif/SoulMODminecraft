package com.example.souldodge;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

public class SoulClient implements ClientModInitializer {
    private static final String FIGHT_SCREEN = "com.example.undertalefight.FightScreen";

    /** Уклонение, которое ждёт конца удара FIGHT. */
    private Integer pending;

    @Override
    public void onInitializeClient() {
        // Ищем второй мод по его ID, имя .jar файла роли не играет.
        boolean hasFight = FabricLoader.getInstance().isModLoaded("undertalefight");

        ClientPlayNetworking.registerGlobalReceiver(StartPayload.ID, (payload, context) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (hasFight && isFightScreen(client.currentScreen)) {
                pending = payload.fightId();
                return;
            }
            open(client, payload.fightId());
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pending == null) {
                return;
            }
            if (client.player == null || !client.player.isAlive()) {
                pending = null;
            } else if (!isFightScreen(client.currentScreen)) {
                int fightId = pending;
                pending = null;
                open(client, fightId);
            }
        });
    }

    private static boolean isFightScreen(Screen screen) {
        return screen != null && screen.getClass().getName().equals(FIGHT_SCREEN);
    }

    private static void open(MinecraftClient client, int fightId) {
        // Если открыт сундук или инвентарь, сначала закрываем его как положено.
        if (client.player != null && client.currentScreen instanceof HandledScreen<?>) {
            client.player.closeHandledScreen();
        }
        client.setScreen(new SoulScreen(fightId));
    }
}
