package main;

import core.InputHandler;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;

public class GamePanel extends JPanel implements Runnable {

    public static final int SCREEN_WIDTH = 1280;
    public static final int SCREEN_HEIGHT = 720;
    public static final int TARGET_FPS = 60;

    private static final Color BG_DARK = new Color(11, 18, 33);
    private static final Color GRID_LINE = new Color(22, 36, 61);
    private static final Color CYAN_ACCENT = new Color(45, 212, 191);
    private static final Color RED_ACCENT = new Color(239, 68, 68);
    private static final Color TEXT_LIGHT = new Color(226, 232, 240);
    private static final Color TEXT_MUTED = new Color(148, 163, 184);

    private Thread gameThread;
    private volatile boolean running = false;

    private final InputHandler input;
    private GameState currentState = GameState.MAIN_MENU;

    private int currentFps = 0;
    private int justPressedCounter = 0;
    private String lastActionLog = "Belum ada aksi";

    public GamePanel() {
        this.input = new InputHandler();

        setPreferredSize(new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT));
        setBackground(BG_DARK);
        setDoubleBuffered(true);
        setFocusable(true);
        addKeyListener(input);

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                input.resetAllKeys();
            }
        });
    }

    public void startGameLoop() {
        if (running) {
            return;
        }
        running = true;
        gameThread = new Thread(this, "ProtocolSkyline-GameLoop");
        gameThread.start();
    }

    @Override
    public void run() {
        final double nsPerTick = 1_000_000_000.0 / TARGET_FPS;
        long lastTime = System.nanoTime();
        double delta = 0.0;

        long fpsTimer = System.currentTimeMillis();
        int frames = 0;

        while (running) {
            long now = System.nanoTime();
            double elapsedTicks = (now - lastTime) / nsPerTick;
            lastTime = now;

            if (elapsedTicks > 5.0) {
                elapsedTicks = 5.0;
            }
            delta += elapsedTicks;

            while (delta >= 1.0) {
                update(1.0 / TARGET_FPS);
                delta -= 1.0;
            }

            repaint();
            frames++;

            if (System.currentTimeMillis() - fpsTimer >= 1000) {
                currentFps = frames;
                frames = 0;
                fpsTimer += 1000;
            }

            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                running = false;
            }
        }
    }

    private void update(double dt) {
        input.update();

        if (currentState == GameState.MAIN_MENU && input.isKeyJustPressed(KeyEvent.VK_ENTER)) {
            currentState = GameState.PLAYING;
            recordAction("ENTER -> Masuk ke PLAYING");
        } else if (currentState == GameState.PLAYING && input.isKeyJustPressed(KeyEvent.VK_ESCAPE)) {
            currentState = GameState.PAUSED;
            recordAction("ESC -> PAUSED");
        } else if (currentState == GameState.PAUSED && input.isKeyJustPressed(KeyEvent.VK_ESCAPE)) {
            currentState = GameState.PLAYING;
            recordAction("ESC -> RESUME PLAYING");
        } else if (currentState == GameState.PAUSED && input.isKeyJustPressed(KeyEvent.VK_ENTER)) {
            currentState = GameState.MAIN_MENU;
            recordAction("ENTER -> Kembali ke MAIN_MENU");
        }

        int[] actionKeys = {
            KeyEvent.VK_SPACE, KeyEvent.VK_J, KeyEvent.VK_K,
            KeyEvent.VK_SHIFT, KeyEvent.VK_L, KeyEvent.VK_Q,
            KeyEvent.VK_H, KeyEvent.VK_E
        };
        for (int key : actionKeys) {
            if (input.isKeyJustPressed(key)) {
                recordAction("JustPressed: " + KeyEvent.getKeyText(key));
            }
        }
    }

    private void recordAction(String message) {
        justPressedCounter++;
        lastActionLog = "#" + justPressedCounter + "  " + message;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
        );
        g2.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_OFF
        );

        drawDiagnosticScreen(g2);

        g2.dispose();
    }

    private void drawDiagnosticScreen(Graphics2D g2) {
        g2.setColor(BG_DARK);
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        g2.setColor(GRID_LINE);
        for (int x = 0; x < SCREEN_WIDTH; x += 40) {
            g2.drawLine(x, 0, x, SCREEN_HEIGHT);
        }
        for (int y = 0; y < SCREEN_HEIGHT; y += 40) {
            g2.drawLine(0, y, SCREEN_WIDTH, y);
        }

        g2.setColor(CYAN_ACCENT);
        g2.fillRect(60, 50, 6, 68);

        g2.setFont(new Font("Consolas", Font.BOLD, 34));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("PROTOCOL: SKYLINE", 82, 84);

        g2.setFont(new Font("Consolas", Font.PLAIN, 16));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("STEP 1 DIAGNOSTIC  |  WINDOW 1280x720  |  FIXED 60 FPS LOOP", 82, 112);

        g2.setColor(new Color(15, 28, 48));
        g2.fillRect(60, 150, 540, 170);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(60, 150, 540, 170);

        g2.setFont(new Font("Consolas", Font.BOLD, 18));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("FPS Real-Time  : " + currentFps + " FPS", 84, 192);
        g2.drawString("Active State   : " + currentState.name(), 84, 228);

        g2.setFont(new Font("Consolas", Font.PLAIN, 15));
        g2.setColor(TEXT_MUTED);
        g2.drawString("Edge-Trigger   : " + lastActionLog, 84, 266);
        g2.drawString("Uji State      : [ENTER] Main Menu <-> Playing | [ESC] Pause", 84, 298);

        g2.setFont(new Font("Consolas", Font.BOLD, 16));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("LIVE INPUT MONITOR (Tahan tombol untuk cek multi-key):", 60, 375);

        int[] keys = {
            KeyEvent.VK_A, KeyEvent.VK_D, KeyEvent.VK_SPACE,
            KeyEvent.VK_J, KeyEvent.VK_K, KeyEvent.VK_SHIFT,
            KeyEvent.VK_L, KeyEvent.VK_Q, KeyEvent.VK_H,
            KeyEvent.VK_E, KeyEvent.VK_ESCAPE, KeyEvent.VK_ENTER
        };
        String[] labels = {
            "A", "D", "SPACE",
            "J", "K", "SHIFT",
            "L", "Q", "H",
            "E", "ESC", "ENTER"
        };

        int startX = 60;
        int startY = 400;
        int boxW = 140;
        int boxH = 54;
        int gap = 16;

        for (int i = 0; i < keys.length; i++) {
            int col = i % 6;
            int row = i / 6;
            int bx = startX + col * (boxW + gap);
            int by = startY + row * (boxH + gap);

            boolean down = input.isKeyDown(keys[i]);
            g2.setColor(down ? CYAN_ACCENT : new Color(18, 30, 52));
            g2.fillRect(bx, by, boxW, boxH);
            g2.setColor(down ? Color.WHITE : new Color(51, 65, 85));
            g2.drawRect(bx, by, boxW, boxH);

            g2.setFont(new Font("Consolas", Font.BOLD, 16));
            g2.setColor(down ? BG_DARK : TEXT_LIGHT);
            g2.drawString(labels[i], bx + 18, by + 33);
        }

        if (currentState == GameState.PAUSED) {
            g2.setColor(new Color(0, 0, 0, 170));
            g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

            g2.setColor(RED_ACCENT);
            g2.drawRect(440, 270, 400, 160);
            g2.setColor(new Color(15, 23, 42, 235));
            g2.fillRect(441, 271, 398, 158);

            g2.setFont(new Font("Consolas", Font.BOLD, 30));
            g2.setColor(RED_ACCENT);
            g2.drawString("OPERATION PAUSED", 495, 335);

            g2.setFont(new Font("Consolas", Font.PLAIN, 15));
            g2.setColor(TEXT_LIGHT);
            g2.drawString("[ESC] Resume   |   [ENTER] Main Menu", 488, 385);
        }
    }

    public GameState getCurrentState() {
        return currentState;
    }

    public void setCurrentState(GameState currentState) {
        this.currentState = currentState;
    }
}