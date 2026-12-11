package echo;

import java.util.Random;

/** A blind stalker. It wanders until it hears something, then investigates. */
public final class Monster extends Entity {
    private int targetX, targetY;
    boolean hunting;
    double seen;                 // how brightly it is currently revealed, 0..1
    double seenX, seenY;         // where the echo last caught it

    Monster(int x, int y) {
        super(x, y);
    }

    void hear(int sx, int sy) {
        targetX = sx;
        targetY = sy;
        hunting = true;
    }

    void reveal() {
        seen = 1;
        seenX = drawX();
        seenY = drawY();
    }

    void update(double dt, Maze maze, int level, Random random) {
        seen = Math.max(0, seen - dt * 0.7);
        if (idle()) {
            if (hunting && x == targetX && y == targetY) hunting = false;
            if (!hunting && (x == targetX && y == targetY || targetX == 0)) pickWanderTarget(maze, random);
            if (!hunting && random.nextDouble() < 0.002) pickWanderTarget(maze, random);
            int[] step = maze.nextStep(x, y, targetX, targetY);
            if (step[0] != x || step[1] != y) headTo(step[0], step[1]);
        }
        double speed = hunting ? Math.min(6.0, 3.8 + level * 0.3) : Math.min(3.0, 1.6 + level * 0.15);
        advance(speed * dt);
    }

    private void pickWanderTarget(Maze maze, Random random) {
        do {
            targetX = 1 + random.nextInt(Maze.W - 2);
            targetY = 1 + random.nextInt(Maze.H - 2);
        } while (!maze.isFloor(targetX, targetY));
    }
}
