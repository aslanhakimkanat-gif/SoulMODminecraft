package com.example.souldodge;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Логика мини-игры без классов Minecraft. Здесь удобно менять сложность. */
public final class SoulGame {
    public static final float WIDTH = 150;
    public static final float HEIGHT = 110;
    public static final float READY_TIME = 1.5f;      // время прочитать подсказку, сек
    public static final float ATTACK_TIME = 6.0f;     // сколько надо продержаться, сек
    public static final float SOUL_HALF = 3;
    public static final int MAX_HEAL = 3;             // зелёных снарядов за один бой

    private static final float SPEED = 85;
    private static final float ORANGE_SPEED = 75;
    private static final float DASH_SPEED = 280;
    private static final float DASH_TIME = 0.16f;
    private static final float DASH_COOLDOWN = 0.45f;
    private static final float GRAVITY = 380;
    private static final float JUMP_SPEED = 150;
    public static final float FLOOR = HEIGHT - SOUL_HALF - 1;
    private static final float[] LINES = {28, 55, 82};
    public static final float SHIELD_RADIUS = 13;

    public enum Soul { RED, BLUE, GREEN, ORANGE, PURPLE }

    public enum Attack {
        AIMED(Soul.RED), RAIN(Soul.RED), WAVES(Soul.RED), COLOR_BARS(Soul.RED),
        HURDLES(Soul.BLUE), SHIELD(Soul.GREEN), BREAKTHROUGH(Soul.ORANGE), LINES(Soul.PURPLE);

        public final Soul soul;

        Attack(Soul soul) {
            this.soul = soul;
        }
    }

    /**
     * WHITE ранит всегда. STILL (синий) ранит, если двигаться.
     * MOVE (оранжевый) ранит, если стоять. HEAL лечит.
     * WALL ломается только рывком. ARROW отбивается щитом.
     */
    public enum Kind { WHITE, STILL, MOVE, HEAL, WALL, ARROW }

    /** Стороны: для щита и стрел. */
    public static final int UP = 0, RIGHT = 1, DOWN = 2, LEFT = 3;

    public static final class Bullet {
        public final Kind kind;
        public final float w, h;
        public float x, y;
        public final float vx, vy;
        public int side;

        Bullet(Kind kind, float x, float y, float w, float h, float vx, float vy) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.vx = vx;
            this.vy = vy;
        }
    }

    /** Какие клавиши сейчас зажаты. */
    public static final class Input {
        public boolean left, right, up, down, action;
    }

    public enum State { PLAYING, HIT, DODGED }

    public final Attack attack;
    public final Soul soul;
    public float soulX = WIDTH / 2;
    public float soulY = HEIGHT / 2;
    public int shield = UP;
    public int healed;
    public final List<Bullet> bullets = new ArrayList<>();

    private final Random random;
    private final boolean fromLeft;
    private State state = State.PLAYING;
    private float time;
    private float nextSpawn = READY_TIME;
    private float nextExtra = READY_TIME + 0.3f;
    private int spawned;
    private float gap = HEIGHT / 2;

    private final Input previous = new Input();
    private float velocityY;
    private float dashLeft;
    private float dashWait;
    private float dashX = 1;
    private float dashY;
    private int line = 1;

    public SoulGame(Random random) {
        // Сначала случайный цвет души, потом случайная атака этого цвета.
        this(random, pick(random));
    }

    public SoulGame(Random random, Attack attack) {
        this.random = random;
        this.attack = attack;
        this.soul = attack.soul;
        this.fromLeft = random.nextBoolean();
        if (soul == Soul.BLUE) {
            soulY = FLOOR;
        } else if (soul == Soul.PURPLE) {
            soulY = LINES[line];
        }
    }

    private static Attack pick(Random random) {
        Soul soul = Soul.values()[random.nextInt(Soul.values().length)];
        List<Attack> options = new ArrayList<>();
        for (Attack a : Attack.values()) {
            if (a.soul == soul) {
                options.add(a);
            }
        }
        return options.get(random.nextInt(options.size()));
    }

    public State state() {
        return state;
    }

    public boolean ready() {
        return time < READY_TIME;
    }

    public boolean dashing() {
        return dashLeft > 0;
    }

    public float timeLeft() {
        return Math.max(0, READY_TIME + ATTACK_TIME - time);
    }

    public static float lineY(int index) {
        return LINES[index];
    }

    public void update(float dt, Input in) {
        // Мелкие шаги, чтобы снаряд не проскочил сквозь сердце при лагах.
        while (dt > 0 && state == State.PLAYING) {
            float step = Math.min(dt, 0.005f);
            dt -= step;
            step(step, in);
        }
    }

    private void step(float dt, Input in) {
        time += dt;
        float oldX = soulX;
        float oldY = soulY;
        move(dt, in);
        boolean moving = Math.abs(soulX - oldX) + Math.abs(soulY - oldY) > 0.0001f;

        previous.left = in.left;
        previous.right = in.right;
        previous.up = in.up;
        previous.down = in.down;
        previous.action = in.action;

        if (!ready()) {
            spawn();
        }

        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.kind == Kind.ARROW) {
                float distance = Math.abs(b.x - WIDTH / 2) + Math.abs(b.y - HEIGHT / 2);
                if (distance <= SHIELD_RADIUS && shield == b.side) {
                    bullets.remove(i);
                } else if (distance <= 4) {
                    state = State.HIT;
                    return;
                }
                continue;
            }
            if (Math.abs(b.x - soulX) < b.w / 2 + SOUL_HALF
                    && Math.abs(b.y - soulY) < b.h / 2 + SOUL_HALF) {
                if (b.kind == Kind.HEAL) {
                    healed = Math.min(MAX_HEAL, healed + 1);
                    bullets.remove(i);
                } else if (b.kind == Kind.WALL && dashing()) {
                    bullets.remove(i);
                } else if (b.kind == Kind.WHITE || b.kind == Kind.WALL
                        || b.kind == Kind.STILL && moving
                        || b.kind == Kind.MOVE && !moving) {
                    state = State.HIT;
                    return;
                }
            }
        }
        bullets.removeIf(b -> b.kind != Kind.ARROW
                && (b.x < -20 || b.x > WIDTH + 20 || b.y < -20 || b.y > HEIGHT + 20));

        if (time >= READY_TIME + ATTACK_TIME) {
            state = State.DODGED;
        }
    }

    private void move(float dt, Input in) {
        int dx = (in.right ? 1 : 0) - (in.left ? 1 : 0);
        int dy = (in.down ? 1 : 0) - (in.up ? 1 : 0);
        switch (soul) {
            case RED -> free(dt, dx, dy, SPEED);
            case ORANGE -> {
                dashWait -= dt;
                if (in.action && !previous.action && dashWait <= 0) {
                    // Рывок туда, куда жмём; без нажатия: навстречу стенам.
                    float length = (float) Math.sqrt(dx * dx + dy * dy);
                    dashX = length == 0 ? 1 : dx / length;
                    dashY = length == 0 ? 0 : dy / length;
                    dashLeft = DASH_TIME;
                    dashWait = DASH_COOLDOWN;
                }
                if (dashLeft > 0) {
                    dashLeft -= dt;
                    soulX = clampX(soulX + dashX * DASH_SPEED * dt);
                    soulY = clampY(soulY + dashY * DASH_SPEED * dt);
                } else {
                    free(dt, dx, dy, ORANGE_SPEED);
                }
            }
            case BLUE -> {
                soulX = clampX(soulX + dx * SPEED * dt);
                if (in.up && soulY >= FLOOR) {
                    velocityY = -JUMP_SPEED;
                }
                if (!in.up && velocityY < -50) {
                    velocityY = -50; // отпустили кнопку: прыжок ниже
                }
                velocityY += GRAVITY * dt;
                soulY += velocityY * dt;
                if (soulY >= FLOOR) {
                    soulY = FLOOR;
                    velocityY = 0;
                } else if (soulY < SOUL_HALF) {
                    soulY = SOUL_HALF;
                    velocityY = 0;
                }
            }
            case PURPLE -> {
                soulX = clampX(soulX + dx * SPEED * dt);
                if (in.up && !previous.up && line > 0) {
                    line--;
                }
                if (in.down && !previous.down && line < LINES.length - 1) {
                    line++;
                }
                float distance = LINES[line] - soulY;
                float jump = 400 * dt;
                soulY += Math.max(-jump, Math.min(jump, distance));
            }
            case GREEN -> {
                // Сердце стоит на месте, WASD поворачивают щит.
                if (in.up && !previous.up) shield = UP;
                if (in.right && !previous.right) shield = RIGHT;
                if (in.down && !previous.down) shield = DOWN;
                if (in.left && !previous.left) shield = LEFT;
            }
        }
    }

    private void free(float dt, int dx, int dy, float speed) {
        if (dx != 0 && dy != 0) {
            speed *= 0.7071f;
        }
        soulX = clampX(soulX + dx * speed * dt);
        soulY = clampY(soulY + dy * speed * dt);
    }

    private void spawn() {
        float direction = fromLeft ? 1 : -1;
        float edge = fromLeft ? -6 : WIDTH + 6;
        switch (attack) {
            case AIMED -> {
                if (due(0.38f)) {
                    int side = random.nextInt(4);
                    float x = side == 0 ? 0 : side == 1 ? WIDTH : random.nextFloat() * WIDTH;
                    float y = side == 2 ? 0 : side == 3 ? HEIGHT : random.nextFloat() * HEIGHT;
                    double angle = Math.atan2(soulY - y, soulX - x) + (random.nextDouble() - 0.5) * 0.5;
                    Kind kind = spawned % 7 == 4 ? Kind.HEAL : Kind.WHITE;
                    bullets.add(new Bullet(kind, x, y, 5, 5,
                            (float) Math.cos(angle) * 62, (float) Math.sin(angle) * 62));
                }
            }
            case RAIN -> {
                if (due(0.16f)) {
                    Kind kind = spawned % 12 == 6 ? Kind.HEAL : Kind.WHITE;
                    bullets.add(new Bullet(kind, 4 + random.nextFloat() * (WIDTH - 8), -4,
                            4, 7, 0, 70));
                }
            }
            case WAVES -> {
                if (due(1.1f)) {
                    // Столб снарядов с проходом, проход смещается плавно.
                    gap = Math.max(22, Math.min(HEIGHT - 22, gap + random.nextInt(61) - 30));
                    for (float y = 4; y < HEIGHT; y += 8) {
                        if (Math.abs(y - gap) > 15) {
                            bullets.add(new Bullet(Kind.WHITE, edge, y, 5, 5, direction * 55, 0));
                        }
                    }
                }
            }
            case COLOR_BARS -> {
                if (due(0.9f)) {
                    Kind kind = random.nextBoolean() ? Kind.STILL : Kind.MOVE;
                    bullets.add(new Bullet(kind, edge, HEIGHT / 2, 6, HEIGHT, direction * 65, 0));
                }
            }
            case HURDLES -> {
                if (due(1.1f)) {
                    if (spawned % 4 == 0) {
                        // Висящая планка: под ней надо проехать, не прыгая.
                        float bottom = HEIGHT - 15;
                        bullets.add(new Bullet(Kind.WHITE, edge, bottom / 2, 6, bottom, direction * 65, 0));
                    } else {
                        float tall = 10 + random.nextInt(10);
                        bullets.add(new Bullet(Kind.WHITE, edge, HEIGHT - tall / 2, 6, tall, direction * 65, 0));
                    }
                }
            }
            case SHIELD -> {
                if (due(Math.max(0.45f, 0.65f - spawned * 0.02f))) {
                    int side = random.nextInt(4);
                    float sx = side == RIGHT ? 1 : side == LEFT ? -1 : 0;
                    float sy = side == DOWN ? 1 : side == UP ? -1 : 0;
                    Bullet arrow = new Bullet(Kind.ARROW, WIDTH / 2 + sx * 75, HEIGHT / 2 + sy * 75,
                            5, 5, -sx * 70, -sy * 70);
                    arrow.side = side;
                    bullets.add(arrow);
                }
            }
            case BREAKTHROUGH -> {
                if (due(1.3f)) {
                    bullets.add(new Bullet(Kind.WALL, WIDTH + 6, HEIGHT / 2, 7, HEIGHT, -50, 0));
                }
                if (time >= nextExtra) {
                    nextExtra += 0.8f;
                    bullets.add(new Bullet(Kind.WHITE, 5 + random.nextFloat() * (WIDTH - 10), -4,
                            5, 5, 0, 42));
                }
            }
            case LINES -> {
                if (due(0.42f)) {
                    boolean left = random.nextBoolean();
                    Kind kind = spawned % 7 == 4 ? Kind.HEAL : Kind.WHITE;
                    bullets.add(new Bullet(kind, left ? -6 : WIDTH + 6, LINES[random.nextInt(LINES.length)],
                            9, 6, left ? 70 : -70, 0));
                }
            }
        }
    }

    /** true, когда пора выпускать следующий снаряд. */
    private boolean due(float interval) {
        if (time < nextSpawn) {
            return false;
        }
        nextSpawn += interval;
        spawned++;
        return true;
    }

    private static float clampX(float x) {
        return Math.max(SOUL_HALF, Math.min(WIDTH - SOUL_HALF, x));
    }

    private static float clampY(float y) {
        return Math.max(SOUL_HALF, Math.min(HEIGHT - SOUL_HALF, y));
    }
}
