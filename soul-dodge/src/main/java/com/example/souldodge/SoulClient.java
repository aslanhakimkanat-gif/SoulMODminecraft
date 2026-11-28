package com.example.souldodge;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

public class SoulClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(StartPayload.ID, (payload, context) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            // Если открыт сундук или инвентарь, сначала закрываем его как положено.
            if (client.player != null && client.currentScreen instanceof HandledScreen<?>) {
                client.player.closeHandledScreen();
            }
            client.setScreen(new SoulScreen(payload.fightId()));
        });
    }
}
