package main;

import core.Camera;
import core.InputHandler;
import core.WorldManager;
import entity.player.CyberVanguard;
import entity.player.PlayableCharacter;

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
    private static final Color CYAN_ACCENT = new Color(45, 212, 191);
    private static final Color RED_ACCENT = new Color(239, 68, 68);
    private static final Color TEXT_LIGHT = new Color(226, 232, 240);
    private static final Color TEXT_MUTED = new Color(148, 163, 184);

    private Thread gameThread;
    private volatile boolean running = false;

    private final InputHandler input;
    private final Camera camera;
    private final WorldManager worldManager;
    private GameState currentState = GameState.PLAYING;

    private int currentFps = 0;

    public GamePanel() {
        this.input = new InputHandler();
        this.camera = new Camera(SCREEN_WIDTH, SCREEN_HEIGHT);
        this.worldManager = new WorldManager(camera);

        PlayableCharacter player = new CyberVanguard(110, 520);
        this.worldManager.setPlayer(player);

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

        // Tombol uji sementara Step 5: [1][2][3] ganti 3 unit android sebelum layar Character Select (Step 10)
        if (input.isKeyJustPressed(KeyEvent.VK_1)) {
            worldManager.switchPlayerUnitInPlace(1);
        } else if (input.isKeyJustPressed(KeyEvent.VK_2)) {
            worldManager.switchPlayerUnitInPlace(2);
        } else if (input.isKeyJustPressed(KeyEvent.VK_3)) {
            worldManager.switchPlayerUnitInPlace(3);
        }

        worldManager.update(dt, input);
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

        worldManager.render(g2);
        drawHud(g2);

        g2.dispose();
    }

    private void drawHud(Graphics2D g2) {
        PlayableCharacter player = worldManager.getPlayer();
        if (player == null) {
            return;
        }

        // HUD Kiri Atas
        g2.setColor(new Color(11, 18, 33, 210));
        g2.fillRect(18, 18, 345, 134);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(18, 18, 345, 134);

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(TEXT_LIGHT);
        g2.drawString(player.getUnitName() + " [" + player.getRoleName() + "]  |  " + currentFps + " FPS", 30, 38);

        drawBar(g2, 30, 48, 215, 14, (double) player.getHp() / player.getMaxHp(),
            new Color(220, 38, 38), "HP " + player.getHp() + "/" + player.getMaxHp());
        drawBar(g2, 30, 68, 215, 11, player.getStamina() / player.getMaxStamina(),
            new Color(234, 179, 8), "STA " + (int) player.getStamina());
        drawBar(g2, 30, 85, 215, 12, (double) player.getEnergy() / PlayableCharacter.MAX_ENERGY,
            new Color(14, 165, 233), "ENG " + player.getEnergy() + "/100");

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(new Color(52, 211, 153));
        g2.drawString("REPAIR KIT [Q/H]: " + player.getRepairKitCount() + "/" + player.getMaxRepairKits(), 30, 118);

        g2.setColor(new Color(125, 211, 252));
        g2.drawString("SKILL [K]: " + player.getSkillName() + " (" + player.getSkillEnergyCost() + " ENG)", 30, 138);

        // HUD Kanan Atas
        g2.setColor(new Color(11, 18, 33, 210));
        g2.fillRect(830, 18, 432, 86);
        g2.setColor(new Color(71, 85, 105));
        g2.drawRect(830, 18, 432, 86);

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(CYAN_ACCENT);
        g2.drawString(worldManager.getCurrentMap().getSectorName(), 846, 40);

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(new Color(250, 204, 21));
        g2.drawString("SKILL POINTS: " + player.getSkillPoints() + " SP", 846, 62);

        g2.setFont(new Font("Consolas", Font.PLAIN, 11));
        g2.setColor(TEXT_MUTED);
        g2.drawString("TEST STEP 5: [1] Vanguard  [2] Arcanist  [3] Phantom", 846, 82);
        g2.drawString("[A/D] [SPACE] [SHIFT/L] [J] Attack [K] Skill [Q/H] Heal", 846, 97);

        if (worldManager.hasActiveNotification()) {
            String msg = worldManager.getNotificationText();
            int boxW = Math.max(460, msg.length() * 9 + 40);
            int boxX = (SCREEN_WIDTH - boxW) / 2;
            g2.setColor(new Color(11, 18, 33, 230));
            g2.fillRect(boxX, 112, boxW, 34);
            g2.setColor(CYAN_ACCENT);
            g2.drawRect(boxX, 112, boxW, 34);
            g2.setFont(new Font("Consolas", Font.BOLD, 14));
            g2.setColor(TEXT_LIGHT);
            g2.drawString(msg, boxX + 20, 134);
        }

        if (currentState == GameState.PAUSED) {
            g2.setColor(new Color(0, 0, 0, 165));
            g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            g2.setFont(new Font("Consolas", Font.BOLD, 30));
            g2.setColor(RED_ACCENT);
            g2.drawString("OPERATION PAUSED  —  [ESC] Resume", 365, 365);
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