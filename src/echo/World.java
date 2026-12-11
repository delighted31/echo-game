package echo;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** All game rules and state. It knows nothing about the screen or keyboard. */
public final class World {
    /** A sound wave travelling through the corridors. */
    static final class Pulse {
        final int x, y, range;
        final int[][] dist;
        final boolean attracts;
        double radius;
        int processed = -1;

        Pulse(Maze maze, int x, int y, int range, boolean attracts) {
            this.x = x;
            this.y = y;
            this.range = range;
            this.attracts = attracts;
            this.dist = maze.distances(x, y);
        }
    }

    enum Event { NONE, PING, SHARD, THROW, CAUGHT, GAME_OVER, LEVEL_CLEAR }

    private static final double PING_COOLDOWN = 1.5;

    private final Random random;
    Maze maze;
    Entity player;
    final List<Monster> monsters = new ArrayList<>();
    final List<int[]> shards = new ArrayList<>();
    final List<Pulse> pulses = new ArrayList<>();
    final double[][] light = new double[Maze.W][Maze.H];
    int exitX, exitY;
    int level = 1, lives = 3, score = 0, stones = 3;
    int faceX = 1, faceY = 0;
    double cooldown, grace, time;

    World(Random random) {
        this.random = random;
        buildLevel();
    }

    void nextLevel() {
        level++;
        buildLevel();
    }

    private void buildLevel() {
        maze = new Maze(random);
        player = new Entity(1, 1);
        int[][] dist = maze.distances(1, 1);

        // The exit goes on the tile farthest from the start.
        exitX = 1;
        exitY = 1;
        for (int x = 0; x < Maze.W; x++) {
            for (int y = 0; y < Maze.H; y++) {
                light[x][y] = 0;
                if (dist[x][y] > dist[exitX][exitY]) {
                    exitX = x;
                    exitY = y;
                }
            }
        }

        shards.clear();
        while (shards.size() < 3) {
            int[] t = randomFloorFarFromStart(dist, 8);
            boolean taken = t[0] == exitX && t[1] == exitY;
            for (int[] s : shards) taken |= s[0] == t[0] && s[1] == t[1];
            if (!taken) shards.add(t);
        }
        stones = 3;
        pulses.clear();
        spawnMonsters();
        cooldown = 0;
        grace = 2;
    }

    private void spawnMonsters() {
        monsters.clear();
        int[][] dist = maze.distances(player.x, player.y);
        int count = Math.min(6, 1 + level);
        for (int i = 0; i < count; i++) {
            int[] t = randomFloorFarFromStart(dist, 15);
            monsters.add(new Monster(t[0], t[1]));
        }
    }

    private int[] randomFloorFarFromStart(int[][] dist, int minimum) {
        while (true) {
            int x = 1 + random.nextInt(Maze.W - 2);
            int y = 1 + random.nextInt(Maze.H - 2);
            if (dist[x][y] >= minimum) return new int[]{x, y};
        }
    }

    boolean canPing() {
        return cooldown <= 0;
    }

    Event ping() {
        if (!canPing()) return Event.NONE;
        cooldown = PING_COOLDOWN;
        pulses.add(new Pulse(maze, player.x, player.y, 16, true));
        return Event.PING;
    }

    /** Throws a stone straight ahead; the noise lures monsters to where it lands. */
    Event throwStone() {
        if (stones <= 0) return Event.NONE;
        int x = player.x, y = player.y;
        for (int i = 0; i < 7 && maze.isFloor(x + faceX, y + faceY); i++) {
            x += faceX;
            y += faceY;
        }
        if (x == player.x && y == player.y) return Event.NONE;
        stones--;
        pulses.add(new Pulse(maze, x, y, 20, true));
        return Event.THROW;
    }

    /** Advances the game. (dx, dy) is the direction the player is holding. */
    Event update(double dt, int dx, int dy, boolean sneaking) {
        time += dt;
        cooldown = Math.max(0, cooldown - dt);
        grace = Math.max(0, grace - dt);

        if (dx != 0 || dy != 0) {
            faceX = dx;
            faceY = dy;
            if (player.idle() && maze.isFloor(player.x + dx, player.y + dy)) {
                player.headTo(player.x + dx, player.y + dy);
            }
        }
        boolean stepped = player.advance((sneaking ? 3.0 : 6.5) * dt);
        // Running footsteps are quiet pulses; sneaking is silent.
        if (stepped && !sneaking) pulses.add(new Pulse(maze, player.x, player.y, 3, true));

        updatePulses(dt);
        for (Monster m : monsters) m.update(dt, maze, level, random);
        for (int x = 0; x < Maze.W; x++) {
            for (int y = 0; y < Maze.H; y++) {
                light[x][y] = Math.max(0, light[x][y] - dt * 0.35);
            }
        }

        for (Monster m : monsters) {
            double gap = Math.hypot(m.drawX() - player.drawX(), m.drawY() - player.drawY());
            if (grace <= 0 && gap < 0.65) return caught();
        }

        for (Iterator<int[]> it = shards.iterator(); it.hasNext(); ) {
            int[] s = it.next();
            if (s[0] == player.x && s[1] == player.y) {
                it.remove();
                score += 100 * level;
                return Event.SHARD;
            }
        }
        if (shards.isEmpty() && player.x == exitX && player.y == exitY) {
            score += 500 * level;
            return Event.LEVEL_CLEAR;
        }
        return Event.NONE;
    }

    private void updatePulses(double dt) {
        for (Iterator<Pulse> it = pulses.iterator(); it.hasNext(); ) {
            Pulse p = it.next();
            p.radius += 18 * dt;
            int front = (int) Math.min(p.radius, p.range);
            if (front > p.processed) {
                for (int x = 0; x < Maze.W; x++) {
                    for (int y = 0; y < Maze.H; y++) {
                        if (p.dist[x][y] > p.processed && p.dist[x][y] <= front) illuminate(x, y, p);
                    }
                }
                for (Monster m : monsters) {
                    int d = p.dist[m.x][m.y];
                    if (d > p.processed && d <= front) {
                        if (p.range > 3) m.reveal();
                        if (p.attracts) m.hear(p.x, p.y);
                    }
                }
                p.processed = front;
            }
            if (p.radius > p.range) it.remove();
        }
    }

    /** Lights a corridor tile and the walls around it. */
    private void illuminate(int cx, int cy, Pulse p) {
        double strength = p.range > 3 ? 1.0 : 0.45;
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int y = cy - 1; y <= cy + 1; y++) {
                if (x >= 0 && y >= 0 && x < Maze.W && y < Maze.H) {
                    light[x][y] = Math.max(light[x][y], strength);
                }
            }
        }
    }

    private Event caught() {
        lives--;
        if (lives <= 0) return Event.GAME_OVER;
        player.place(1, 1);
        pulses.clear();
        spawnMonsters();
        grace = 2;
        return Event.CAUGHT;
    }
}
