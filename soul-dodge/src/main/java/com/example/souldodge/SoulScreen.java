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
    private final SoulGame.Input input = new SoulGame.Input();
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

    private boolean down(int... keys) {
        if (client == null) {
            return false;
        }
        for (int key : keys) {
            if (InputUtil.isKeyPressed(client.getWindow().getHandle(), key)) {
                return true;
            }
        }
        return false;
    }

    private void readKeys() {
        input.left = down(GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_LEFT);
        input.right = down(GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_RIGHT);
        input.up = down(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_UP)
                || game.soul == SoulGame.Soul.BLUE && down(GLFW.GLFW_KEY_SPACE);
        input.down = down(GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_DOWN);
        input.action = down(GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER);
    }

    private void send(boolean hit) {
        if (!sent && client != null && client.getNetworkHandler() != null) {
            sent = true;
            ClientPlayNetworking.send(new ResultPayload(fightId, hit, game.healed));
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
            readKeys();
            int healedBefore = game.healed;
            game.update(dt, input);
            if (game.healed > healedBefore && client != null && client.player != null) {
                client.player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.5f, 1.8f);
            }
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
        if (game.soul == SoulGame.Soul.PURPLE) {
            for (int i = 0; i < 3; i++) {
                int ly = y + Math.round(SoulGame.lineY(i));
                context.fill(x, ly, x + w, ly + 1, 0xFF7A30A0);
            }
        }
        drawBullets(context, x, y);
        for (SoulGame.Shot shot : game.shots) {
            int sx = x + Math.round(shot.x);
            int sy = y + Math.round(shot.y);
            context.fill(sx - 3, sy - 1, sx + 3, sy + 1, 0xFFFFEE30);
        }

        int hx = x + Math.round(game.soulX);
        int hy = y + Math.round(game.soulY);
        boolean blink = game.state() == SoulGame.State.HIT && (now / 80) % 2 == 0;
        if (game.dashing()) {
            context.fill(hx - 7, hy - 6, hx + 8, hy + 6, 0x66FF9020); // след рывка
        }
        if (!blink) {
            drawHeart(context, hx - 4, hy - 4, soulColor());
        }
        if (game.soul == SoulGame.Soul.GREEN) {
            drawShield(context, hx, hy);
        }
        context.disableScissor();

        String title = switch (game.state()) {
            case PLAYING -> String.format("%s %.1f", soulName(), game.timeLeft());
            case HIT -> "Попадание!";
            case DODGED -> "Увернулся!";
        };
        int color = game.state() == SoulGame.State.HIT ? 0xFFFF4040
                : game.state() == SoulGame.State.DODGED ? 0xFF40FF60 : soulColor();
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(title), width / 2, y - 28, color);
        if (game.healed > 0) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("Лечение +" + game.healed), width / 2, y - 16, 0xFF40FF60);
        }
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(controls()), width / 2, y + h + 10, game.ready() ? 0xFFFFFF60 : 0xFFAAAAAA);
        String tip = tip();
        if (!tip.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal(tip), width / 2, y + h + 22, 0xFFCCCCCC);
        }
    }

    private void drawBullets(DrawContext context, int x, int y) {
        for (SoulGame.Bullet b : game.bullets) {
            int left = x + Math.round(b.x - b.w / 2);
            int top = y + Math.round(b.y - b.h / 2);
            int right = left + Math.round(b.w);
            int bottom = top + Math.round(b.h);
            int color = switch (b.kind) {
                case WHITE, ARROW -> 0xFFFFFFFF;
                case STILL -> 0xFF30C8FF;
                case MOVE -> 0xFFFF9020;
                case HEAL -> 0xFF30E050;
                // Повреждённая большая стена светлеет.
                case WALL -> b.hp == 2 ? 0xFF4878E8 : b.hp == 1 && b.w > 7 ? 0xFF78A8FF : 0xFF2850D0;
            };
            context.fill(left, top, right, bottom, color);
            if (b.kind == SoulGame.Kind.WALL) {
                for (int row = top; row < bottom; row += 8) { // кирпичные швы
                    context.fill(left, row, right, row + 1, 0xFF0A1850);
                }
            } else if (b.kind == SoulGame.Kind.HEAL) {
                context.fill(left + 2, top + 1, right - 2, bottom - 1, 0xFFFFFFFF);
                context.fill(left + 1, top + 2, right - 1, bottom - 2, 0xFFFFFFFF);
            }
        }
    }

    private void drawHeart(DrawContext context, int left, int top, int color) {
        for (int row = 0; row < HEART.length; row++) {
            for (int col = 0; col < HEART[row].length(); col++) {
                if (HEART[row].charAt(col) == 'X') {
                    context.fill(left + col, top + row, left + col + 1, top + row + 1, color);
                }
            }
        }
    }

    private void drawShield(DrawContext context, int cx, int cy) {
        int r = (int) SoulGame.SHIELD_RADIUS - 2;
        int color = 0xFF60FFFF;
        switch (game.shield) {
            case SoulGame.UP -> context.fill(cx - 10, cy - r - 2, cx + 11, cy - r + 1, color);
            case SoulGame.DOWN -> context.fill(cx - 10, cy + r - 1, cx + 11, cy + r + 2, color);
            case SoulGame.LEFT -> context.fill(cx - r - 2, cy - 10, cx - r + 1, cy + 11, color);
            default -> context.fill(cx + r - 1, cy - 10, cx + r + 2, cy + 11, color);
        }
    }

    private int soulColor() {
        return switch (game.soul) {
            case RED -> 0xFFFF2020;
            case BLUE -> 0xFF3060FF;
            case GREEN -> 0xFF20D040;
            case ORANGE -> 0xFFFF9020;
            case PURPLE -> 0xFFB040E0;
            case YELLOW -> 0xFFFFEE30;
        };
    }

    private String soulName() {
        return switch (game.soul) {
            case RED -> "Красная душа";
            case BLUE -> "Синяя душа";
            case GREEN -> "Зелёная душа";
            case ORANGE -> "Оранжевая душа";
            case PURPLE -> "Фиолетовая душа";
            case YELLOW -> "Жёлтая душа";
        };
    }

    private String controls() {
        return switch (game.soul) {
            case RED -> "WASD: летать";
            case BLUE -> "A/D: идти, W или пробел: прыжок";
            case GREEN -> "WASD: повернуть щит";
            case ORANGE -> "WASD: летать, Z/Enter: рывок";
            case PURPLE -> "A/D: по линии, W/S: сменить линию";
            case YELLOW -> "WASD: летать, Z/Enter: стрелять";
        };
    }

    private String tip() {
        return switch (game.attack) {
            case COLOR_BARS -> "Синий: замри. Оранжевый: двигайся";
            case BREAKTHROUGH -> "Синие стены ломай рывком";
            case HURDLES -> "Под высокой планкой не прыгай";
            case SHIELD -> "Отбивай стрелы щитом";
            case AIMED, RAIN, LINES -> "Зелёные лечат";
            case WAVES -> "Пролетай в проходы";
            case SHOOTING -> "Расстреливай синие стены";
        };
    }
}
