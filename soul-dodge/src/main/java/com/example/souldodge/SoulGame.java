package com.example.souldodge;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Логика мини-игры без классов Minecraft. Здесь удобно менять сложность. */
public final class SoulGame {
    public static final float WIDTH = 150;
    public static final float HEIGHT = 110;
    public static final float READY_TIME = 0.8f;      // пауза перед снарядами, сек
    public static final float ATTACK_TIME = 5.0f;     // сколько надо продержаться, сек
    public static final float SOUL_SPEED = 85;        // пикселей в секунду
    public static final float BULLET_SPEED = 62;
    public static final float SPAWN_INTERVAL = 0.38f;
    public static final float HIT_DISTANCE = 5.5f;
    private static final float SOUL_HALF = 4;

    public static final class Bullet {
        public float x, y;
        final float vx, vy;

        Bullet(float x, float y, float vx, float vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }

    public enum State { PLAYING, HIT, DODGED }

    public float soulX = WIDTH / 2;
    public float soulY = HEIGHT / 2;
    public final List<Bullet> bullets = new ArrayList<>();
    private final Random random;
    private float time;
    private float nextSpawn = READY_TIME;
    private State state = State.PLAYING;

    public SoulGame(Random random) {
        this.random = random;
    }

    public State state() {
        return state;
    }

    public float timeLeft() {
        return Math.max(0, READY_TIME + ATTACK_TIME - time);
    }

    /** dirX и dirY: -1, 0 или 1. dt: прошедшее время в секундах. */
    public void update(float dt, int dirX, int dirY) {
        // Мелкие шаги, чтобы снаряд не проскочил сквозь сердце при лагах.
        while (dt > 0 && state == State.PLAYING) {
            float step = Math.min(dt, 0.01f);
            dt -= step;
            step(step, dirX, dirY);
        }
    }

    private void step(float dt, int dirX, int dirY) {
        time += dt;
        float speed = dirX != 0 && dirY != 0 ? SOUL_SPEED * 0.7071f : SOUL_SPEED;
        soulX = clamp(soulX + dirX * speed * dt, SOUL_HALF, WIDTH - SOUL_HALF);
        soulY = clamp(soulY + dirY * speed * dt, SOUL_HALF, HEIGHT - SOUL_HALF);

        if (time >= nextSpawn) {
            spawn();
            nextSpawn += SPAWN_INTERVAL;
        }

        for (Bullet b : bullets) {
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            float dx = b.x - soulX;
            float dy = b.y - soulY;
            if (dx * dx + dy * dy < HIT_DISTANCE * HIT_DISTANCE) {
                state = State.HIT;
                return;
            }
        }
        bullets.removeIf(b -> b.x < -10 || b.x > WIDTH + 10 || b.y < -10 || b.y > HEIGHT + 10);

        if (time >= READY_TIME + ATTACK_TIME) {
            state = State.DODGED;
        }
    }

    /** Снаряд появляется у случайной стороны и летит примерно в сторону сердца. */
    private void spawn() {
        int side = random.nextInt(4);
        float x = side == 0 ? 0 : side == 1 ? WIDTH : random.nextFloat() * WIDTH;
        float y = side == 2 ? 0 : side == 3 ? HEIGHT : random.nextFloat() * HEIGHT;
        double angle = Math.atan2(soulY - y, soulX - x) + (random.nextDouble() - 0.5) * 0.5;
        bullets.add(new Bullet(x, y,
                (float) Math.cos(angle) * BULLET_SPEED,
                (float) Math.sin(angle) * BULLET_SPEED));
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
