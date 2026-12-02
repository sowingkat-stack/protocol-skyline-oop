package main;

import core.Camera;
import core.InputHandler;
import entity.player.CyberVanguard;
import entity.player.PlayableCharacter;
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

    private final List<Platform> testPlatforms = new ArrayList<>();
    private final double testMapWidth = 2400.0;
    private final double pitKillY = 820.0;
    private PlayableCharacter player;

    private int currentFps = 0;
    private String statusBanner = "";
    private double statusBannerTimer = 0.0;

    public GamePanel() {
        this.input = new InputHandler();
        this.camera = new Camera(SCREEN_WIDTH, SCREEN_HEIGHT);
        this.camera.setMapBounds(testMapWidth, SCREEN_HEIGHT);

        initStep3Arena();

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

    private void initStep3Arena() {
        testPlatforms.add(new Platform(0, 600, 620, 120));
        testPlatforms.add(new Platform(360, 490, 140, 24));
        testPlatforms.add(new MovingPlatform(700, 560, 180, 24, 1020, 560, 130));
        testPlatforms.add(new Platform(1240, 540, 420, 180));
        testPlatforms.add(new Platform(1480, 430, 80, 110));
        testPlatforms.add(new MovingPlatform(1720, 520, 160, 24, 1720, 340, 110));
        testPlatforms.add(new Platform(1940, 360, 460, 360));

        player = new CyberVanguard(120, 520);
        camera.snapTo(player);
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

        if (statusBannerTimer > 0.0) {
            statusBannerTimer = Math.max(0.0, statusBannerTimer - dt);
        }

        for (Platform platform : testPlatforms) {
            platform.update(dt);
        }

        // Tombol diagnostik: [T] uji kena 35 damage (white hit-flash, tanpa post-hit invincibility)
        if (input.isKeyJustPressed(KeyEvent.VK_T)) {
            int hpBefore = player.getHp();
            player.takeDamage(35, player.isFacingRight() ? -240.0 : 240.0);
            player.addEnergy(20);
            int actualDmg = hpBefore - player.getHp();
            if (actualDmg > 0) {
                camera.triggerShake(5.5, 0.14);
                showBanner("HIT: -" + actualDmg + " HP" + (player.isShieldActive() ? " (SHIELD 80%)" : " (WHITE FLASH)"));
            } else if (player.isRespawnProtected()) {
                showBanner("RESPAWN PROTECTION AKTIF (KEBAL 1.2s)");
            } else if (player.isDodging()) {
                showBanner("DODGE ROLL I-FRAMES!");
            }
        }

        player.update(dt, input, testPlatforms, testMapWidth, pitKillY);

        if (!player.isAlive()) {
            String msg = player.didFallIntoPit()
                ? String.format("JATUH JURANG! lastSafe=(%.0f, %.0f) -> Respawn + Kebal 1.2s", player.getLastSafeX(), player.getLastSafeY())
                : "HP HABIS! -> Respawn + Kebal 1.2s";
            showBanner(msg);
            player.respawnAt(120, 520);
            camera.snapTo(player);
        }

        camera.follow(player, dt);
    }

    private void showBanner(String text) {
        statusBanner = text;
        statusBannerTimer = 2.4;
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

        drawStep3Scene(g2);

        g2.dispose();
    }

    private void drawStep3Scene(Graphics2D g2) {
        g2.setColor(BG_DARK);
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        g2.setColor(GRID_LINE);
        int offsetX = (int) -(camera.getX() * 0.4) % 48;
        for (int x = offsetX; x < SCREEN_WIDTH; x += 48) {
            g2.drawLine(x, 0, x, SCREEN_HEIGHT);
        }
        for (int y = 0; y < SCREEN_HEIGHT; y += 48) {
            g2.drawLine(0, y, SCREEN_WIDTH, y);
        }

        for (Platform platform : testPlatforms) {
            platform.render(g2, camera);
        }

        int safeX = camera.worldToScreenX(player.getLastSafeX());
        int safeY = camera.worldToScreenY(player.getLastSafeY() + player.getHeight() - 8);
        g2.setColor(new Color(250, 204, 21, 160));
        g2.fillRect(safeX + 10, safeY, 16, 8);

        player.render(g2, camera);

        g2.setColor(new Color(15, 28, 48, 220));
        g2.fillRect(18, 18, 320, 128);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(18, 18, 320, 128);

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(TEXT_LIGHT);
        g2.drawString(player.getUnitName() + " [" + player.getRoleName() + "]  |  " + currentFps + " FPS", 30, 39);

        drawBar(g2, 30, 48, 220, 14, (double) player.getHp() / player.getMaxHp(),
            new Color(220, 38, 38), "HP " + player.getHp() + "/" + player.getMaxHp());
        drawBar(g2, 30, 68, 220, 11, player.getStamina() / player.getMaxStamina(),
            new Color(234, 179, 8), "STA " + (int) player.getStamina());
        drawBar(g2, 30, 85, 220, 12, (double) player.getEnergy() / PlayableCharacter.MAX_ENERGY,
            new Color(14, 165, 233), "ENG " + player.getEnergy() + "/100");

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(new Color(52, 211, 153));
        g2.drawString("REPAIR KIT [Q/H]: " + player.getRepairKitCount() + "/" + player.getMaxRepairKits(), 30, 120);

        g2.setFont(new Font("Consolas", Font.PLAIN, 12));
        g2.setColor(TEXT_MUTED);
        g2.drawString("lastSafe: (" + (int) player.getLastSafeX() + "," + (int) player.getLastSafeY() + ")", 30, 138);

        g2.setColor(new Color(15, 28, 48, 200));
        g2.fillRect(640, 18, 622, 64);
        g2.setColor(new Color(51, 65, 85));
        g2.drawRect(640, 18, 622, 64);
        g2.setFont(new Font("Consolas", Font.PLAIN, 13));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("[A/D] Jalan  [SPACE] Lompat  [SHIFT/L] Dodge Roll  [J] Tebas  [K] Shield", 654, 42);
        g2.setColor(TEXT_LIGHT);
        g2.drawString("[Q/H] Repair Kit (0.8s)  [T] Tes Hit (White Flash)  [ESC] Pause", 654, 66);

        if (statusBannerTimer > 0.0) {
            g2.setColor(new Color(15, 23, 42, 225));
            g2.fillRect(340, 100, 600, 34);
            g2.setColor(new Color(250, 204, 21));
            g2.drawRect(340, 100, 600, 34);
            g2.setFont(new Font("Consolas", Font.BOLD, 14));
            g2.drawString(statusBanner, 360, 122);
        }

        if (currentState == GameState.PAUSED) {
            g2.setColor(new Color(0, 0, 0, 165));
            g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            g2.setFont(new Font("Consolas", Font.BOLD, 30));
            g2.setColor(RED_ACCENT);
            g2.drawString("PAUSED  —  Tekan [ESC] untuk lanjut", 355, 365);
        }
    }

    private void drawBar(Graphics2D g2, int x, int y, int w, int h, double ratio, Color fill, String label) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(x, y, w, h);
        g2.setColor(fill);
        g2.fillRect(x, y, (int) Math.round(w * clamped), h);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(x, y, w - 1, h - 1);

        g2.setFont(new Font("Consolas", Font.PLAIN, 11));
        g2.setColor(TEXT_LIGHT);
        g2.drawString(label, x + w + 8, y + h - 2);
    }

    public GameState getCurrentState() { return currentState; }
    public void setCurrentState(GameState currentState) { this.currentState = currentState; }
}