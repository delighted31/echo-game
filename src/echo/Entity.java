package echo;

/** Anything that glides from one tile to the next. */
public class Entity {
    int x, y;           // tile we are standing on or leaving
    int toX, toY;       // tile we are heading to
    double progress;    // 0..1 between the two

    Entity(int x, int y) {
        place(x, y);
    }

    final void place(int newX, int newY) {
        x = toX = newX;
        y = toY = newY;
        progress = 0;
    }

    boolean idle() {
        return x == toX && y == toY;
    }

    void headTo(int nx, int ny) {
        toX = nx;
        toY = ny;
        progress = 0;
    }

    /** Moves along the current step. Returns true when a tile is reached. */
    boolean advance(double tiles) {
        if (idle()) return false;
        progress += tiles;
        if (progress < 1) return false;
        place(toX, toY);
        return true;
    }

    double drawX() {
        return x + (toX - x) * progress;
    }

    double drawY() {
        return y + (toY - y) * progress;
    }
}
