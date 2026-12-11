package echo;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JPanel;
import javax.swing.Timer;

/** Keyboard input, the game loop and all drawing. */
public final class GamePanel extends JPanel {
    private static final int T = 30;                       // tile size in pixels
    private static final int HUD = 44;
    private static final int WIDTH = Maze.W * T;
    private static final int HEIGHT = Maze.H * T + HUD;
    private static final Path SCORE_FILE = Path.of(System.getProperty("user.home"), ".echo_highscore");
    private static final Color CYAN = new Color(90, 230, 255);

    private enum Screen { TITLE, PLAYING, PAUSED, LEVEL_CLEAR, GAME_OVER }

    private Screen screen = Screen.TITLE;
    private World world = new World(new Random());
    private final List<Integer> held = new ArrayList<>();   // newest direction key last
    private boolean sneaking;
    private int highScore = loadHighScore();
    private long lastTick;

    GamePanel() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { press(e.getKeyCode()); }
            @Override public void keyReleased(KeyEvent e) { release(e.getKeyCode()); }
        });
        addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                held.clear();
                sneaking = false;
                if (screen == Screen.PLAYING) screen = Screen.PAUSED;
            }
        });
    }

    void start() {
        requestFocusInWindow();
        lastTick = System.nanoTime();
        new Timer(15, e -> tick()).start();
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastTick) / 1e9);
        lastTick = now;
        if (screen == Screen.PLAYING) {
            int dx = 0, dy = 0;
            if (!held.isEmpty()) {
                switch (held.get(held.size() - 1)) {
                    case KeyEvent.VK_LEFT, KeyEvent.VK_A -> dx = -1;
                    case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> dx = 1;
                    case KeyEvent.VK_UP, KeyEvent.VK_W -> dy = -1;
                    default -> dy = 1;
                }
            }
            react(world.update(dt, dx, dy, sneaking));
        }
        repaint();
    }

    private void react(World.Event event) {
        switch (event) {
            case PING -> Sound.sweep(1200, 500, 350);
            case THROW -> Sound.sweep(300, 120, 150);
            case SHARD -> Sound.sweep(700, 1500, 220);
            case CAUGHT -> Sound.sweep(220, 60, 500);
            case LEVEL_CLEAR -> {
                Sound.sweep(500, 1600, 600);
                screen = Screen.LEVEL_CLEAR;
                saveHighScore();
            }
            case GAME_OVER -> {
                Sound.sweep(200, 40, 900);
                screen = Screen.GAME_OVER;
                saveHighScore();
            }
            default -> { }
        }
    }

    private void press(int key) {
        switch (key) {
            case KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN,
                 KeyEvent.VK_A, KeyEvent.VK_D, KeyEvent.VK_W, KeyEvent.VK_S -> {
                if (!held.contains(key)) held.add(key);
            }
            case KeyEvent.VK_SHIFT -> sneaking = true;
            case KeyEvent.VK_SPACE -> {
                if (screen == Screen.PLAYING) react(world.ping());
            }
            case KeyEvent.VK_Q -> {
                if (screen == Screen.PLAYING) react(world.throwStone());
            }
            case KeyEvent.VK_P -> {
                if (screen == Screen.PLAYING) screen = Screen.PAUSED;
                else if (screen == Screen.PAUSED) screen = Screen.PLAYING;
            }
            case KeyEvent.VK_ENTER -> {
                if (screen == Screen.TITLE || screen == Screen.GAME_OVER) {
                    world = new World(new Random());
                    screen = Screen.PLAYING;
                } else if (screen == Screen.LEVEL_CLEAR) {
                    world.nextLevel();
                    screen = Screen.PLAYING;
                }
            }
            default -> { }
        }
    }

    private void release(int key) {
        held.remove(Integer.valueOf(key));
        if (key == KeyEvent.VK_SHIFT) sneaking = false;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (screen == Screen.TITLE) {
            drawTitle(g);
        } else {
            drawWorld(g);
            drawHud(g);
            if (screen == Screen.PAUSED) banner(g, "PAUSED", "Press P to continue");
            if (screen == Screen.LEVEL_CLEAR) banner(g, "LEVEL " + world.level + " CLEARED", "Press ENTER to go deeper");
            if (screen == Screen.GAME_OVER) banner(g, "THEY FOUND YOU", "Score " + world.score + "  -  ENTER to retry");
        }
        g.dispose();
    }

    private void drawWorld(Graphics2D g) {
        g.translate(0, HUD);
        for (int x = 0; x < Maze.W; x++) {
            for (int y = 0; y < Maze.H; y++) {
                double l = world.light[x][y];
                if (l <= 0) continue;
                g.setColor(world.maze.isFloor(x, y) ? shade(new Color(14, 40, 56), l) : shade(new Color(50, 160, 190), l));
                g.fillRect(x * T, y * T, T - 1, T - 1);
            }
        }

        for (World.Pulse p : world.pulses) {
            if (p.range <= 3) continue;
            g.setColor(new Color(160, 245, 255, 110));
            for (int x = 0; x < Maze.W; x++) {
                for (int y = 0; y < Maze.H; y++) {
                    if (p.dist[x][y] == p.processed) g.fillOval(x * T + 9, y * T + 9, 12, 12);
                }
            }
        }

        double twinkle = 0.5 + 0.5 * Math.sin(world.time * 4);
        for (int[] s : world.shards) {
            double visible = Math.max(world.light[s[0]][s[1]], 0.15 + 0.2 * twinkle);
            g.setColor(shade(new Color(255, 215, 80), visible));
            int cx = s[0] * T + T / 2, cy = s[1] * T + T / 2;
            g.fillPolygon(new int[]{cx, cx + 7, cx, cx - 7}, new int[]{cy - 10, cy, cy + 10, cy}, 4);
        }

        boolean open = world.shards.isEmpty();
        double exitLight = open ? 1 : world.light[world.exitX][world.exitY];
        if (exitLight > 0) {
            g.setColor(shade(open ? new Color(80, 255, 140) : new Color(130, 130, 130), exitLight));
            g.fillRoundRect(world.exitX * T + 4, world.exitY * T + 4, T - 8, T - 8, 8, 8);
        }

        for (Monster m : world.monsters) {
            double near = 1 - Math.hypot(m.drawX() - world.player.drawX(), m.drawY() - world.player.drawY()) / 3.5;
            if (near > 0) drawMonster(g, m.drawX(), m.drawY(), near, m.hunting);
            else if (m.seen > 0) drawMonster(g, m.seenX, m.seenY, m.seen, m.hunting);
        }

        int px = (int) (world.player.drawX() * T) + T / 2;
        int py = (int) (world.player.drawY() * T) + T / 2;
        boolean blink = world.grace > 0 && (int) (world.time * 10) % 2 == 0;
        g.setColor(new Color(90, 230, 255, 45));
        g.fillOval(px - 20, py - 20, 40, 40);
        g.setColor(blink ? Color.GRAY : Color.WHITE);
        g.fillOval(px - 8, py - 8, 16, 16);
        g.setColor(CYAN);
        g.fillOval(px + world.faceX * 7 - 3, py + world.faceY * 7 - 3, 6, 6);
        g.translate(0, -HUD);
    }

    private void drawMonster(Graphics2D g, double mx, double my, double alpha, boolean hunting) {
        int cx = (int) (mx * T) + T / 2;
        int cy = (int) (my * T) + T / 2;
        Color body = hunting ? new Color(255, 50, 70) : new Color(180, 80, 255);
        g.setColor(shade(body, alpha));
        g.fillOval(cx - 11, cy - 11, 22, 22);
        g.setColor(shade(Color.WHITE, alpha));
        g.fillOval(cx - 6, cy - 4, 4, 4);
        g.fillOval(cx + 2, cy - 4, 4, 4);
    }

    private void drawHud(Graphics2D g) {
        g.setColor(new Color(8, 14, 22));
        g.fillRect(0, 0, WIDTH, HUD);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
        g.setColor(CYAN);
        g.drawString("LEVEL " + world.level + "   LIVES " + world.lives + "   SHARDS " + (3 - world.shards.size())
                + "/3   STONES " + world.stones + "   SCORE " + world.score + "   BEST " + Math.max(highScore, world.score), 14, 27);
        g.setColor(world.canPing() ? CYAN : Color.DARK_GRAY);
        g.drawString(world.canPing() ? "PING READY" : "charging", WIDTH - 120, 27);
    }

    private void drawTitle(Graphics2D g) {
        center(g, "E C H O", 64, CYAN, 170);
        center(g, "You are blind in the dark. Sound is your only sight.", 18, Color.WHITE, 220);
        center(g, "But they can hear it too.", 18, new Color(255, 80, 100), 248);
        String[] help = {
            "ARROWS / WASD   move        SHIFT   sneak (silent)",
            "SPACE   sonar ping          Q   throw a decoy stone",
            "P   pause",
            "Collect 3 shards, then reach the green exit."
        };
        for (int i = 0; i < help.length; i++) center(g, help[i], 15, Color.LIGHT_GRAY, 330 + i * 30);
        center(g, "Press ENTER to start", 22, CYAN, 510);
        center(g, "Best score: " + highScore, 15, Color.GRAY, 550);
    }

    private void banner(Graphics2D g, String title, String subtitle) {
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRect(0, HUD, WIDTH, HEIGHT - HUD);
        center(g, title, 40, CYAN, HEIGHT / 2 - 10);
        center(g, subtitle, 18, Color.WHITE, HEIGHT / 2 + 30);
    }

    private void center(Graphics2D g, String text, int size, Color color, int y) {
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, size));
        g.setColor(color);
        g.drawString(text, (WIDTH - g.getFontMetrics().stringWidth(text)) / 2, y);
    }

    private static Color shade(Color c, double alpha) {
        int a = (int) (255 * Math.max(0, Math.min(1, alpha)));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    private static int loadHighScore() {
        try {
            return Integer.parseInt(Files.readString(SCORE_FILE).trim());
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    private void saveHighScore() {
        if (world.score <= highScore) return;
        highScore = world.score;
        try {
            Files.writeString(SCORE_FILE, Integer.toString(highScore));
        } catch (IOException ignored) {
            // The score simply will not persist.
        }
    }
}
