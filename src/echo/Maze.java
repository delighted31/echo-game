package echo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** A random maze with a few loops, plus breadth-first path finding. */
public final class Maze {
    public static final int W = 31;
    public static final int H = 21;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final boolean[][] floor = new boolean[W][H];

    public Maze(Random random) {
        carve(random);
        addLoops(random, 40);
    }

    /** Recursive-backtracker generation, using an explicit stack. */
    private void carve(Random random) {
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[]{1, 1});
        floor[1][1] = true;
        List<int[]> order = new ArrayList<>(Arrays.asList(DIRS));
        while (!stack.isEmpty()) {
            int[] cell = stack.peek();
            Collections.shuffle(order, random);
            boolean moved = false;
            for (int[] d : order) {
                int nx = cell[0] + d[0] * 2;
                int ny = cell[1] + d[1] * 2;
                if (nx > 0 && ny > 0 && nx < W - 1 && ny < H - 1 && !floor[nx][ny]) {
                    floor[cell[0] + d[0]][cell[1] + d[1]] = true;
                    floor[nx][ny] = true;
                    stack.push(new int[]{nx, ny});
                    moved = true;
                    break;
                }
            }
            if (!moved) stack.pop();
        }
    }

    /** Knocks out some walls so the player can circle around monsters. */
    private void addLoops(Random random, int count) {
        while (count > 0) {
            int x = 1 + random.nextInt(W - 2);
            int y = 1 + random.nextInt(H - 2);
            boolean horizontal = isFloor(x - 1, y) && isFloor(x + 1, y);
            boolean vertical = isFloor(x, y - 1) && isFloor(x, y + 1);
            if (!floor[x][y] && (horizontal ^ vertical)) {
                floor[x][y] = true;
                count--;
            }
        }
    }

    public boolean isFloor(int x, int y) {
        return x >= 0 && y >= 0 && x < W && y < H && floor[x][y];
    }

    /** Walking distance from (sx, sy) to every tile; -1 means unreachable. */
    public int[][] distances(int sx, int sy) {
        int[][] dist = new int[W][H];
        for (int[] column : dist) Arrays.fill(column, -1);
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        dist[sx][sy] = 0;
        queue.add(new int[]{sx, sy});
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int[] d : DIRS) {
                int nx = c[0] + d[0];
                int ny = c[1] + d[1];
                if (isFloor(nx, ny) && dist[nx][ny] < 0) {
                    dist[nx][ny] = dist[c[0]][c[1]] + 1;
                    queue.add(new int[]{nx, ny});
                }
            }
        }
        return dist;
    }

    /** The neighbouring tile that is one step closer to the target. */
    public int[] nextStep(int x, int y, int tx, int ty) {
        int[][] dist = distances(tx, ty);
        for (int[] d : DIRS) {
            int nx = x + d[0];
            int ny = y + d[1];
            if (isFloor(nx, ny) && dist[nx][ny] >= 0 && dist[nx][ny] < dist[x][y]) {
                return new int[]{nx, ny};
            }
        }
        return new int[]{x, y};
    }
}
