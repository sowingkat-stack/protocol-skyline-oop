package main;

import core.Camera;
import core.InputHandler;
import world.MovingPlatform;
import world.Platform;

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
import java.util.ArrayList;
import java.util.List;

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
    private final Camera camera;
    private GameState currentState = GameState.PLAYING;

    // Preview objek Step 2 (akan diganti WorldManager & PlayableCharacter di Step 3-4)
    private final List<Platform> previewPlatforms = new ArrayList<>();
    private double cameraProbeX = 200.0;
    private final double previewMapWidth = 2400.0;

    private int currentFps = 0;

    public GamePanel() {
        this.input = new InputHandler();
        this.camera = new Camera(SCREEN_WIDTH, SCREEN_HEIGHT);
        this.camera.setMapBounds(previewMapWidth, SCREEN_HEIGHT);

        initStep2PreviewWorld();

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

    private void initStep2PreviewWorld() {
        previewPlatforms.add(new Platform(0, 600, 620, 120));
        previewPlatforms.add(new MovingPlatform(700, 560, 180, 24, 1020, 560, 130));
        previewPlatforms.add(new Platform(1240, 540, 420, 180));
        previewPlatforms.add(new MovingPlatform(1720, 520, 160, 24, 1720, 320, 110));
        previewPlatforms.add(new Platform(1940, 360, 460, 360));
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

        if (currentState == GameState.PLAYING && input.isKeyJustPressed(KeyEvent.VK_ESCAPE)) {
            currentState = GameState.PAUSED;
            return;
        } else if (currentState == GameState.PAUSED && input.isKeyJustPressed(KeyEvent.VK_ESCAPE)) {
            currentState = GameState.PLAYING;
            return;
        }

        if (currentState != GameState.PLAYING) {
            return;
        }

        // Kontrol probe kamera Step 2 untuk menguji smooth tracking & clamping
        double probeSpeed = 520.0;
        if (input.isKeyDown(KeyEvent.VK_A)) {
            cameraProbeX -= probeSpeed * dt;
        }
        if (input.isKeyDown(KeyEvent.VK_D)) {
            cameraProbeX += probeSpeed * dt;
        }
        cameraProbeX = Math.max(20.0, Math.min(previewMapWidth - 20.0, cameraProbeX));

        if (input.isKeyJustPressed(KeyEvent.VK_K)) {
            camera.triggerShake(8.0, 0.25);
        }

        for (Platform platform : previewPlatforms) {
            platform.update(dt);
        }

        camera.followPoint(cameraProbeX, 420.0, dt);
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

        drawStep2Preview(g2);

        g2.dispose();
    }

    private void drawStep2Preview(Graphics2D g2) {
        g2.setColor(BG_DARK);
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        // Parallax grid latar dunia Stratos-01
        g2.setColor(GRID_LINE);
        int offsetX = (int) -(camera.getX() * 0.4) % 48;
        for (int x = offsetX; x < SCREEN_WIDTH; x += 48) {
            g2.drawLine(x, 0, x, SCREEN_HEIGHT);
        }
        for (int y = 0; y < SCREEN_HEIGHT; y += 48) {
            g2.drawLine(0, y, SCREEN_WIDTH, y);
        }

        // Render seluruh platform lewat Camera
        for (Platform platform : previewPlatforms) {
            platform.render(g2, camera);
        }

        // Penanda probe kamera
        int px = camera.worldToScreenX(cameraProbeX);
        int py = camera.worldToScreenY(420.0);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(px - 18, py - 18, 36, 36);
        g2.drawLine(px - 26, py, px + 26, py);
        g2.drawLine(px, py - 26, px, py + 26);

        // Info HUD Diagnostik Step 2
        g2.setColor(new Color(15, 28, 48, 220));
        g2.fillRect(20, 20, 610, 108);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(20, 20, 610, 108);

        g2.setFont(new Font("Consolas", Font.BOLD, 16));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("STEP 2: OOP CONTRACTS + CAMERA + MOVING PLATFORM  |  " + currentFps + " FPS", 36, 48);

        g2.setFont(new Font("Consolas", Font.PLAIN, 14));
        g2.setColor(TEXT_MUTED);
        g2.drawString(
            String.format("Camera X: %.1f / %.0f   |   Probe X: %.1f",
                camera.getX(), camera.getMapWidth() - SCREEN_WIDTH, cameraProbeX),
            36, 76
        );
        g2.setColor(CYAN_ACCENT);
        g2.drawString("[A/D] Geser Kamera & Cek Clamping   |   [K] Tes Screen Shake   |   [ESC] Pause", 36, 104);

        if (currentState == GameState.PAUSED) {
            g2.setColor(new Color(0, 0, 0, 165));
            g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            g2.setFont(new Font("Consolas", Font.BOLD, 30));
            g2.setColor(RED_ACCENT);
            g2.drawString("PAUSED  —  Tekan [ESC] untuk lanjut", 355, 365);
        }
    }

    public GameState getCurrentState() { return currentState; }
    public void setCurrentState(GameState currentState) { this.currentState = currentState; }
}