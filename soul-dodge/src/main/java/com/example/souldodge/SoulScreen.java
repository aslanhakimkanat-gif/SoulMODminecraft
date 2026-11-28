package com.example.souldodge;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

public class SoulScreen extends Screen {
    private static final long RESULT_MS = 600;
    private static final String[] HEART = {
            ".XX...XX.",
            "XXXX.XXXX",
            "XXXXXXXXX",
            "XXXXXXXXX",
            ".XXXXXXX.",
            "..XXXXX..",
            "...XXX...",
            "....X....",
    };

    private final int fightId;
    private final SoulGame game = new SoulGame(new Random());
    private long lastFrame = -1;
    private long finishedAt = -1;
    private boolean sent;

    public SoulScreen(int fightId) {
        super(Text.literal("SOUL"));
        this.fightId = fightId;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private boolean down(int key) {
        return client != null && InputUtil.isKeyPressed(client.getWindow().getHandle(), key);
    }

    private int axis(int negative, int negativeArrow, int positive, int positiveArrow) {
        int value = 0;
        if (down(negative) || down(negativeArrow)) value--;
        if (down(positive) || down(positiveArrow)) value++;
        return value;
    }

    private void send(boolean hit) {
        if (!sent && client != null && client.getNetworkHandler() != null) {
            sent = true;
            ClientPlayNetworking.send(new ResultPayload(fightId, hit));
        }
    }

    @Override
    public void tick() {
        if (finishedAt >= 0 && Util.getMeasuringTimeMs() - finishedAt >= RESULT_MS) {
            close();
        }
    }

    /** Если экран закрыли до конца игры (Esc), это считается попаданием. */
    @Override
    public void removed() {
        send(true);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x99000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        long now = Util.getMeasuringTimeMs();
        float dt = lastFrame < 0 ? 0 : Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;

        if (finishedAt < 0) {
            game.update(dt,
                    axis(GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_RIGHT),
                    axis(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_DOWN));
            if (game.state() != SoulGame.State.PLAYING) {
                finishedAt = now;
                boolean hit = game.state() == SoulGame.State.HIT;
                send(hit);
                if (hit && client != null && client.player != null) {
                    client.player.playSound(SoundEvents.ENTITY_PLAYER_HURT, 1f, 1f);
                }
            }
        }

        int w = (int) SoulGame.WIDTH;
        int h = (int) SoulGame.HEIGHT;
        int x = (width - w) / 2;
        int y = (height - h) / 2;

        context.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xFFFFFFFF);
        context.fill(x, y, x + w, y + h, 0xFF000000);

        context.enableScissor(x, y, x + w, y + h);
        for (SoulGame.Bullet b : game.bullets) {
            int bx = x + Math.round(b.x);
            int by = y + Math.round(b.y);
            context.fill(bx - 1, by - 3, bx + 2, by + 4, 0xFFFFFFFF);
            context.fill(bx - 3, by - 1, bx + 4, by + 2, 0xFFFFFFFF);
        }
        boolean blink = game.state() == SoulGame.State.HIT && (now / 80) % 2 == 0;
        if (!blink) {
            int hx = x + Math.round(game.soulX) - 4;
            int hy = y + Math.round(game.soulY) - 4;
            for (int row = 0; row < HEART.length; row++) {
                for (int col = 0; col < HEART[row].length(); col++) {
                    if (HEART[row].charAt(col) == 'X') {
                        context.fill(hx + col, hy + row, hx + col + 1, hy + row + 1, 0xFFFF2020);
                    }
                }
            }
        }
        context.disableScissor();

        String title = switch (game.state()) {
            case PLAYING -> String.format("Уворачивайся! %.1f", game.timeLeft());
            case HIT -> "Попадание!";
            case DODGED -> "Увернулся!";
        };
        int color = game.state() == SoulGame.State.HIT ? 0xFFFF4040
                : game.state() == SoulGame.State.DODGED ? 0xFF40FF60 : 0xFFFFFFFF;
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(title), width / 2, y - 16, color);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("WASD / стрелки"), width / 2, y + h + 10, 0xFFAAAAAA);
    }
}
