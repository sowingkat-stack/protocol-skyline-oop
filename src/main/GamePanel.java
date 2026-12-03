package main;

import core.Camera;
import core.ControlConfig;
import core.Difficulty;
import core.DisplayManager;
import core.ScreenMode;
import core.GameAction;
import core.InputHandler;
import core.SoundManager;
import core.SoundManager.BgmTrack;
import core.SoundManager.Sfx;
import core.WorldManager;
import core.XboxControllerReader.XboxInput;
import entity.enemy.Boss;
import entity.enemy.FinalBossVex;
import entity.player.PlayableCharacter;
import ui.MenuRenderer;
import world.DroppedPoint;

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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class GamePanel extends JPanel implements Runnable {

    public static final int SCREEN_WIDTH = 1280;
    public static final int SCREEN_HEIGHT = 720;
    public static final int TARGET_FPS = 60;

    private static final Color BG_DARK = new Color(11, 18, 33);
    private static final Color CYAN_ACCENT = new Color(45, 212, 191);
    private static final Color AMBER_ACCENT = new Color(250, 204, 21);
    private static final Color RED_ACCENT = new Color(239, 68, 68);
    private static final Color GREEN_XBOX = new Color(34, 197, 94);
    private static final Color TEXT_LIGHT = new Color(226, 232, 240);
    private static final Color TEXT_MUTED = new Color(148, 163, 184);

    private Thread gameThread;
    private volatile boolean running = false;

    private final InputHandler input;
    private final Camera camera;
    private final WorldManager worldManager;
    private final MenuRenderer menuRenderer;
    private DisplayManager displayManager;
    private GameState currentState = GameState.MAIN_MENU;

    private int currentFps = 0;
    private double uiAnimTimer = 0.0;

    // Transformasi viewport untuk scaling 16:9 presisi di Windowed / Borderless / Fullscreen
    private double renderScale = 1.0;
    private double renderOffsetX = 0.0;
    private double renderOffsetY = 0.0;

    // State Main Menu, Character Select, & Prologue
    private int mainMenuSelected = 0; // 0: Start, 1: Controls, 2: Display, 3: Exit
    private int selectedUnitIndex = 0; // 0: Vanguard, 1: Arcanist, 2: Phantom
    private Difficulty selectedDifficulty = Difficulty.NORMAL;
    private boolean charSelectDifficultyFocused = false;
    private int prologueSlideIndex = 0;
    private double prologueCharProgress = 0.0;

    // Trailing Boss HP Bar animation
    private double bossTrailRatio = 1.0;
    private Boss lastTrackedBoss = null;

    // State Pause & Custom Control Mapping
    private boolean controlsMenuOpen = false;
    private boolean controlsOpenedFromMainMenu = false;
    private int selectedRow = 0;
    private int selectedCol = 0;
    private boolean waitingForRebind = false;

    // State Dialog NPC
    private String activeDialogSpeaker = "";
    private String activeDialogText = "";

    // State Tech-Merchant Shop
    private int shopSelectedIndex = 0;
    private String shopFeedback = "Pilih modul peningkatan lalu tekan [ENTER / A / Klik].";
    private Color shopFeedbackColor = CYAN_ACCENT;

    // State Layar Kematian (SIGNAL LOST)
    private double deathScreenTimer = 0.0;
    private int deathSelectedBtn = 0; // 0: Respawn, 1: Main Menu

    public GamePanel() {
        this.input = new InputHandler();
        this.camera = new Camera(SCREEN_WIDTH, SCREEN_HEIGHT);
        this.worldManager = new WorldManager(camera);
        this.menuRenderer = new MenuRenderer();
        SoundManager.getInstance();

        setPreferredSize(new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT));
        setBackground(BG_DARK);
        setDoubleBuffered(true);
        setFocusable(true);
        addKeyListener(input);
        addMouseListener(input);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int vx = toVirtualX(e.getX());
                int vy = toVirtualY(e.getY());
                if (vx >= 0 && vx <= SCREEN_WIDTH && vy >= 0 && vy <= SCREEN_HEIGHT) {
                    handleMouseClick(vx, vy);
                }
            }
        });

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                input.resetAllKeys();
            }
        });
    }

    public void setDisplayManager(DisplayManager displayManager) {
        this.displayManager = displayManager;
    }

    private int toVirtualX(int screenX) {
        return (int) Math.round((screenX - renderOffsetX) / Math.max(0.01, renderScale));
    }

    private int toVirtualY(int screenY) {
        return (int) Math.round((screenY - renderOffsetY) / Math.max(0.01, renderScale));
    }

    private String getScreenModeLabel() {
        return (displayManager != null) ? displayManager.getCurrentMode().getDisplayName() : ScreenMode.WINDOWED.getDisplayName();
    }

    private void cycleDisplayMode() {
        if (displayManager == null) {
            return;
        }
        ScreenMode next = displayManager.cycleMode();
        SoundManager.getInstance().play(Sfx.UI_CONFIRM, 0.75f);
        input.resetAllKeys();
        if (currentState == GameState.PLAYING) {
            worldManager.showNotification("MODE LAYAR: " + next.getDisplayName());
        }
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
        uiAnimTimer += dt;

        // Shortcut layar global: [F11] atau [ALT + ENTER] ganti Windowed / Borderless / Fullscreen
        if (!waitingForRebind) {
            boolean altEnter = input.isKeyJustPressed(KeyEvent.VK_ENTER) && input.isKeyDown(KeyEvent.VK_ALT);
            if (input.isKeyJustPressed(KeyEvent.VK_F11) || altEnter) {
                cycleDisplayMode();
                return;
            }
        }

        // Shortcut audio global: [F2] Mute/Unmute semua audio, [F3] Toggle BGM
        if (input.isKeyJustPressed(KeyEvent.VK_F2)) {
            SoundManager.getInstance().toggleMute();
            if (!SoundManager.getInstance().isMuted()) {
                SoundManager.getInstance().play(Sfx.UI_CONFIRM, 0.7f);
            }
        } else if (input.isKeyJustPressed(KeyEvent.VK_F3)) {
            SoundManager.getInstance().toggleBgm();
            SoundManager.getInstance().play(Sfx.UI_MOVE, 0.7f);
        }

        syncBgmState();

        switch (currentState) {
            case MAIN_MENU:
                updateMainMenuState();
                return;
            case CHAR_SELECT:
                updateCharSelectState();
                return;
            case PROLOGUE:
                updatePrologueState(dt);
                return;
            case PAUSED:
                updatePausedAndControlsMenu();
                return;
            case DIALOG:
                updateDialogState();
                return;
            case SHOP:
                updateShopState();
                return;
            case DEAD:
                updateDeadState(dt);
                return;
            case VICTORY:
                updateVictoryState();
                return;
            case PLAYING:
                updatePlayingState(dt);
                return;
        }
    }

    // =========================================================================
    // STATE UPDATES: MAIN_MENU -> CHAR_SELECT -> PROLOGUE -> PLAYING
    // =========================================================================

    private void syncBgmState() {
        SoundManager sm = SoundManager.getInstance();
        boolean shouldDuck = (currentState == GameState.PAUSED
            || currentState == GameState.DIALOG
            || currentState == GameState.SHOP);
        sm.setDucked(shouldDuck);

        if (currentState == GameState.DEAD) {
            sm.setBgmTrack(BgmTrack.NONE);
        } else if (currentState == GameState.MAIN_MENU
                || currentState == GameState.CHAR_SELECT
                || currentState == GameState.PROLOGUE) {
            sm.setBgmTrack(BgmTrack.MENU);
        } else if (currentState == GameState.VICTORY) {
            sm.setBgmTrack(BgmTrack.VICTORY);
        } else if (worldManager.isInBossFight()) {
            sm.setBgmTrack(BgmTrack.BOSS);
        } else {
            int mapId = worldManager.getCurrentMap().getMapId();
            if (mapId == 2) sm.setBgmTrack(BgmTrack.EXPLORE_S2);
            else if (mapId == 3) sm.setBgmTrack(BgmTrack.EXPLORE_S3);
            else if (mapId == 4) sm.setBgmTrack(BgmTrack.SANCTUM_S4);
            else sm.setBgmTrack(BgmTrack.EXPLORE);
        }
    }

    private void updateMainMenuState() {
        if (controlsMenuOpen) {
            updateControlsMenuLogic();
            return;
        }

        if (input.isKeyJustPressed(KeyEvent.VK_W) || input.isKeyJustPressed(KeyEvent.VK_UP)
                || input.getXbox().isJustPressed(XboxInput.DPAD_UP) || input.getXbox().isJustPressed(XboxInput.LS_UP)) {
            mainMenuSelected = (mainMenuSelected + 3) % 4;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_S) || input.isKeyJustPressed(KeyEvent.VK_DOWN)
                || input.getXbox().isJustPressed(XboxInput.DPAD_DOWN) || input.getXbox().isJustPressed(XboxInput.LS_DOWN)) {
            mainMenuSelected = (mainMenuSelected + 1) % 4;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_ENTER) || input.isKeyJustPressed(KeyEvent.VK_SPACE)
                || input.getXbox().isJustPressed(XboxInput.A)) {
            executeMainMenuOption(mainMenuSelected);
        }
    }

    private void executeMainMenuOption(int option) {
        if (option == 2) {
            cycleDisplayMode();
            return;
        }
        SoundManager.getInstance().play(Sfx.UI_CONFIRM);
        if (option == 0) {
            currentState = GameState.CHAR_SELECT;
            input.resetAllKeys();
        } else if (option == 1) {
            controlsMenuOpen = true;
            controlsOpenedFromMainMenu = true;
            waitingForRebind = false;
            input.resetAllKeys();
        } else {
            SoundManager.getInstance().shutdown();
            input.getXbox().shutdown();
            System.exit(0);
        }
    }

    private void updateCharSelectState() {
        if (input.isKeyJustPressed(KeyEvent.VK_ESCAPE) || input.getXbox().isJustPressed(XboxInput.B)) {
            SoundManager.getInstance().play(Sfx.UI_MOVE);
            currentState = GameState.MAIN_MENU;
            input.resetAllKeys();
            return;
        }

        // Toggle fokus antara kartu Unit dan bilah Difficulty
        if (input.isKeyJustPressed(KeyEvent.VK_W) || input.isKeyJustPressed(KeyEvent.VK_UP)
                || input.isKeyJustPressed(KeyEvent.VK_S) || input.isKeyJustPressed(KeyEvent.VK_DOWN)
                || input.getXbox().isJustPressed(XboxInput.DPAD_UP) || input.getXbox().isJustPressed(XboxInput.DPAD_DOWN)
                || input.getXbox().isJustPressed(XboxInput.LS_UP) || input.getXbox().isJustPressed(XboxInput.LS_DOWN)) {
            charSelectDifficultyFocused = !charSelectDifficultyFocused;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        }

        // Shortcut cepat ganti Difficulty kapan saja: [Q/E] atau [LB/RB]
        if (input.isKeyJustPressed(KeyEvent.VK_Q) || input.getXbox().isJustPressed(XboxInput.LB)) {
            selectedDifficulty = selectedDifficulty.previous();
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_E) || input.getXbox().isJustPressed(XboxInput.RB)) {
            selectedDifficulty = selectedDifficulty.next();
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        }

        if (input.isKeyJustPressed(KeyEvent.VK_A) || input.isKeyJustPressed(KeyEvent.VK_LEFT)
                || input.getXbox().isJustPressed(XboxInput.DPAD_LEFT) || input.getXbox().isJustPressed(XboxInput.LS_LEFT)) {
            if (charSelectDifficultyFocused) {
                selectedDifficulty = selectedDifficulty.previous();
            } else {
                selectedUnitIndex = (selectedUnitIndex + 2) % 3;
            }
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_D) || input.isKeyJustPressed(KeyEvent.VK_RIGHT)
                || input.getXbox().isJustPressed(XboxInput.DPAD_RIGHT) || input.getXbox().isJustPressed(XboxInput.LS_RIGHT)) {
            if (charSelectDifficultyFocused) {
                selectedDifficulty = selectedDifficulty.next();
            } else {
                selectedUnitIndex = (selectedUnitIndex + 1) % 3;
            }
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_ENTER) || input.isKeyJustPressed(KeyEvent.VK_SPACE)
                || input.getXbox().isJustPressed(XboxInput.A)) {
            SoundManager.getInstance().play(Sfx.UI_CONFIRM);
            beginPrologue();
        }
    }

    private void beginPrologue() {
        prologueSlideIndex = 0;
        prologueCharProgress = 0.0;
        currentState = GameState.PROLOGUE;
        input.resetAllKeys();
    }

    private void updatePrologueState(double dt) {
        String fullBody = MenuRenderer.PROLOGUE_SLIDES[prologueSlideIndex][1];
        if (prologueCharProgress < fullBody.length()) {
            prologueCharProgress = Math.min(fullBody.length(), prologueCharProgress + dt * 62.0);
        }

        if (input.isKeyJustPressed(KeyEvent.VK_ESCAPE) || input.getXbox().isJustPressed(XboxInput.B)) {
            launchOperationFromPrologue();
            return;
        }

        if (input.isKeyJustPressed(KeyEvent.VK_ENTER) || input.isKeyJustPressed(KeyEvent.VK_SPACE)
                || input.isActionJustPressed(GameAction.INTERACT) || input.getXbox().isJustPressed(XboxInput.A)) {
            advancePrologueSlide();
        }
    }

    private void advancePrologueSlide() {
        SoundManager.getInstance().play(Sfx.UI_CONFIRM, 0.75f);
        String fullBody = MenuRenderer.PROLOGUE_SLIDES[prologueSlideIndex][1];
        if ((int) prologueCharProgress < fullBody.length()) {
            prologueCharProgress = fullBody.length();
            return;
        }
        if (prologueSlideIndex < MenuRenderer.PROLOGUE_SLIDES.length - 1) {
            prologueSlideIndex++;
            prologueCharProgress = 0.0;
        } else {
            launchOperationFromPrologue();
        }
    }

    private void launchOperationFromPrologue() {
        worldManager.startNewOperation(selectedUnitIndex, selectedDifficulty);
        lastTrackedBoss = null;
        bossTrailRatio = 1.0;
        currentState = GameState.PLAYING;
        input.resetAllKeys();
    }

    private void updatePlayingState(double dt) {
        if (!worldManager.isTransitioning()) {
            if (input.isKeyJustPressed(KeyEvent.VK_F1)) {
                currentState = GameState.PAUSED;
                controlsMenuOpen = true;
                controlsOpenedFromMainMenu = false;
                waitingForRebind = false;
                input.resetAllKeys();
                return;
            }
            if (input.isActionJustPressed(GameAction.PAUSE)) {
                currentState = GameState.PAUSED;
                controlsMenuOpen = false;
                controlsOpenedFromMainMenu = false;
                waitingForRebind = false;
                input.resetAllKeys();
                return;
            }
        }

        worldManager.update(dt, input);

        Boss boss = worldManager.getActiveBoss();
        if (boss != lastTrackedBoss) {
            lastTrackedBoss = boss;
            bossTrailRatio = (boss != null) ? ((double) boss.getHp() / boss.getMaxHp()) : 1.0;
        } else if (boss != null) {
            double hpRatio = Math.max(0.0, (double) boss.getHp() / boss.getMaxHp());
            if (bossTrailRatio > hpRatio) {
                bossTrailRatio = Math.max(hpRatio, bossTrailRatio - dt * 0.45);
            } else {
                bossTrailRatio = hpRatio;
            }
        }

        if (worldManager.consumeDeathScreenRequest()) {
            deathScreenTimer = 0.0;
            deathSelectedBtn = 0;
            currentState = GameState.DEAD;
            input.resetAllKeys();
        } else if (worldManager.consumeVictoryRequest()) {
            currentState = GameState.VICTORY;
            input.resetAllKeys();
        } else if (worldManager.consumeDialogRequest()) {
            activeDialogSpeaker = worldManager.getPendingDialogSpeaker();
            activeDialogText = worldManager.getPendingDialogText();
            currentState = GameState.DIALOG;
            input.resetAllKeys();
        } else if (worldManager.consumeShopRequest()) {
            shopSelectedIndex = 0;
            shopFeedback = "Pilih modul peningkatan lalu tekan [ENTER / A / Klik].";
            shopFeedbackColor = CYAN_ACCENT;
            currentState = GameState.SHOP;
            input.resetAllKeys();
        }
    }

    private void updateDeadState(double dt) {
        deathScreenTimer += dt;
        // Jeda aman 0,35 detik agar tidak tidak sengaja kepencet Respawn saat mati
        if (deathScreenTimer < 0.35) {
            return;
        }

        if (input.isKeyJustPressed(KeyEvent.VK_A) || input.isKeyJustPressed(KeyEvent.VK_LEFT)
                || input.getXbox().isJustPressed(XboxInput.DPAD_LEFT) || input.getXbox().isJustPressed(XboxInput.LS_LEFT)) {
            deathSelectedBtn = 0;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_D) || input.isKeyJustPressed(KeyEvent.VK_RIGHT)
                || input.getXbox().isJustPressed(XboxInput.DPAD_RIGHT) || input.getXbox().isJustPressed(XboxInput.LS_RIGHT)) {
            deathSelectedBtn = 1;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_M) || input.getXbox().isJustPressed(XboxInput.B)) {
            SoundManager.getInstance().play(Sfx.UI_MOVE);
            currentState = GameState.MAIN_MENU;
            input.resetAllKeys();
        } else if (input.isKeyJustPressed(KeyEvent.VK_ENTER) || input.isKeyJustPressed(KeyEvent.VK_SPACE)
                || input.getXbox().isJustPressed(XboxInput.A)) {
            if (deathSelectedBtn == 0) {
                worldManager.confirmRespawn();
                lastTrackedBoss = null;
                bossTrailRatio = 1.0;
                currentState = GameState.PLAYING;
                input.resetAllKeys();
            } else {
                SoundManager.getInstance().play(Sfx.UI_MOVE);
                currentState = GameState.MAIN_MENU;
                input.resetAllKeys();
            }
        }
    }

    private void updateVictoryState() {
        if (input.isKeyJustPressed(KeyEvent.VK_ENTER) || input.isKeyJustPressed(KeyEvent.VK_ESCAPE)
                || input.getXbox().isJustPressed(XboxInput.A)) {
            currentState = GameState.PLAYING;
            input.resetAllKeys();
        } else if (input.isKeyJustPressed(KeyEvent.VK_M) || input.getXbox().isJustPressed(XboxInput.B)) {
            currentState = GameState.MAIN_MENU;
            input.resetAllKeys();
        } else if (input.isKeyJustPressed(KeyEvent.VK_R) || input.getXbox().isJustPressed(XboxInput.X)) {
            worldManager.restartOperation();
            currentState = GameState.PLAYING;
            input.resetAllKeys();
        }
    }

    private void updateDialogState() {
        if (input.isActionJustPressed(GameAction.INTERACT)
                || input.isKeyJustPressed(KeyEvent.VK_ENTER)
                || input.isKeyJustPressed(KeyEvent.VK_SPACE)
                || input.isKeyJustPressed(KeyEvent.VK_ESCAPE)
                || input.getXbox().isJustPressed(XboxInput.A)
                || input.getXbox().isJustPressed(XboxInput.B)) {
            currentState = GameState.PLAYING;
            input.resetAllKeys();
        }
    }

    private void updateShopState() {
        if (input.isKeyJustPressed(KeyEvent.VK_ESCAPE)
                || input.getXbox().isJustPressed(XboxInput.B)
                || input.getXbox().isJustPressed(XboxInput.START)) {
            currentState = GameState.PLAYING;
            input.resetAllKeys();
            return;
        }

        if (input.isKeyJustPressed(KeyEvent.VK_W) || input.isKeyJustPressed(KeyEvent.VK_UP)
                || input.getXbox().isJustPressed(XboxInput.DPAD_UP) || input.getXbox().isJustPressed(XboxInput.LS_UP)) {
            shopSelectedIndex = (shopSelectedIndex + 3) % 4;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_S) || input.isKeyJustPressed(KeyEvent.VK_DOWN)
                || input.getXbox().isJustPressed(XboxInput.DPAD_DOWN) || input.getXbox().isJustPressed(XboxInput.LS_DOWN)) {
            shopSelectedIndex = (shopSelectedIndex + 1) % 4;
            SoundManager.getInstance().play(Sfx.UI_MOVE);
        } else if (input.isKeyJustPressed(KeyEvent.VK_ENTER)
                || input.isKeyJustPressed(KeyEvent.VK_SPACE)
                || input.isActionJustPressed(GameAction.INTERACT)
                || input.getXbox().isJustPressed(XboxInput.A)) {
            executeShopSelection(shopSelectedIndex);
        }
    }

    private void executeShopSelection(int index) {
        PlayableCharacter player = worldManager.getPlayer();
        if (player == null) return;

        switch (index) {
            case 0:
                if (player.getNextHpUpgradeCost() < 0) {
                    shopFeedback = "Chassis Armor sudah mencapai Level Maksimal (Lv 5/5)!";
                    shopFeedbackColor = AMBER_ACCENT;
                    SoundManager.getInstance().play(Sfx.UI_ERROR);
                } else if (player.upgradeMaxHp()) {
                    shopFeedback = "BERHASIL! Max HP meningkat menjadi " + player.getMaxHp() + ".";
                    shopFeedbackColor = GREEN_XBOX;
                    SoundManager.getInstance().play(Sfx.PICKUP_SP);
                } else {
                    shopFeedback = "Skill Points tidak cukup! Butuh " + player.getNextHpUpgradeCost() + " SP.";
                    shopFeedbackColor = RED_ACCENT;
                    SoundManager.getInstance().play(Sfx.UI_ERROR);
                }
                break;

            case 1:
                if (player.getNextAtkUpgradeCost() < 0) {
                    shopFeedback = "Weapon Overclock sudah mencapai Level Maksimal (Lv 5/5)!";
                    shopFeedbackColor = AMBER_ACCENT;
                    SoundManager.getInstance().play(Sfx.UI_ERROR);
                } else if (player.upgradeAttackDamage()) {
                    shopFeedback = "BERHASIL! Attack Power meningkat menjadi " + player.getAttackDamage() + ".";
                    shopFeedbackColor = GREEN_XBOX;
                    SoundManager.getInstance().play(Sfx.PICKUP_SP);
                } else {
                    shopFeedback = "Skill Points tidak cukup! Butuh " + player.getNextAtkUpgradeCost() + " SP.";
                    shopFeedbackColor = RED_ACCENT;
                    SoundManager.getInstance().play(Sfx.UI_ERROR);
                }
                break;

            case 2:
                if (player.getNextKitUpgradeCost() < 0) {
                    shopFeedback = "Kapasitas Repair Kit sudah Maksimal (5/5 Slot)!";
                    shopFeedbackColor = AMBER_ACCENT;
                    SoundManager.getInstance().play(Sfx.UI_ERROR);
                } else if (player.upgradeRepairKitCap()) {
                    shopFeedback = "BERHASIL! Kapasitas Repair Kit kini " + player.getMaxRepairKits() + " (Terisi Penuh).";
                    shopFeedbackColor = GREEN_XBOX;
                    SoundManager.getInstance().play(Sfx.PICKUP_SP);
                } else {
                    shopFeedback = "Skill Points tidak cukup! Butuh " + player.getNextKitUpgradeCost() + " SP.";
                    shopFeedbackColor = RED_ACCENT;
                    SoundManager.getInstance().play(Sfx.UI_ERROR);
                }
                break;

            default:
                currentState = GameState.PLAYING;
                input.resetAllKeys();
                break;
        }
    }

    private void updatePausedAndControlsMenu() {
        if (controlsMenuOpen) {
            updateControlsMenuLogic();
            return;
        }

        if (input.isActionJustPressed(GameAction.PAUSE) || input.isKeyJustPressed(KeyEvent.VK_ENTER)
                || input.getXbox().isJustPressed(XboxInput.A)) {
            currentState = GameState.PLAYING;
            input.resetAllKeys();
        } else if (input.isKeyJustPressed(KeyEvent.VK_C) || input.isKeyJustPressed(KeyEvent.VK_F1)
                || input.getXbox().isJustPressed(XboxInput.Y)) {
            controlsMenuOpen = true;
            controlsOpenedFromMainMenu = false;
        } else if (input.isKeyJustPressed(KeyEvent.VK_V) || input.getXbox().isJustPressed(XboxInput.RB)) {
            cycleDisplayMode();
        } else if (input.isKeyJustPressed(KeyEvent.VK_M) || input.getXbox().isJustPressed(XboxInput.BACK)) {
            currentState = GameState.MAIN_MENU;
            controlsMenuOpen = false;
            input.resetAllKeys();
        }
    }

    private void updateControlsMenuLogic() {
        GameAction[] actions = GameAction.values();

        if (waitingForRebind) {
            if (input.isKeyJustPressed(KeyEvent.VK_ESCAPE) || input.getXbox().isJustPressed(XboxInput.BACK)) {
                waitingForRebind = false;
                input.cancelCapture();
                return;
            }

            GameAction targetAction = actions[selectedRow];
            if (selectedCol == 0) {
                int capturedCode = input.consumeCapturedKeyboardOrMouse();
                if (capturedCode != 0) {
                    input.getConfig().rebindKeyboardOrMouse(targetAction, capturedCode);
                    waitingForRebind = false;
                    input.resetAllKeys();
                }
            } else {
                XboxInput capturedXbox = input.consumeCapturedXboxInput();
                if (capturedXbox != null) {
                    input.getConfig().rebindXbox(targetAction, capturedXbox);
                    waitingForRebind = false;
                }
            }
            return;
        }

        if (input.isKeyJustPressed(KeyEvent.VK_ESCAPE) || input.getXbox().isJustPressed(XboxInput.B)
                || input.getXbox().isJustPressed(XboxInput.START)) {
            controlsMenuOpen = false;
            input.resetAllKeys();
            return;
        }

        if (input.isKeyJustPressed(KeyEvent.VK_W) || input.isKeyJustPressed(KeyEvent.VK_UP)
                || input.getXbox().isJustPressed(XboxInput.DPAD_UP) || input.getXbox().isJustPressed(XboxInput.LS_UP)) {
            selectedRow = (selectedRow - 1 + actions.length) % actions.length;
        } else if (input.isKeyJustPressed(KeyEvent.VK_S) || input.isKeyJustPressed(KeyEvent.VK_DOWN)
                || input.getXbox().isJustPressed(XboxInput.DPAD_DOWN) || input.getXbox().isJustPressed(XboxInput.LS_DOWN)) {
            selectedRow = (selectedRow + 1) % actions.length;
        } else if (input.isKeyJustPressed(KeyEvent.VK_A) || input.isKeyJustPressed(KeyEvent.VK_LEFT)
                || input.getXbox().isJustPressed(XboxInput.DPAD_LEFT) || input.getXbox().isJustPressed(XboxInput.LS_LEFT)) {
            selectedCol = 0;
        } else if (input.isKeyJustPressed(KeyEvent.VK_D) || input.isKeyJustPressed(KeyEvent.VK_RIGHT)
                || input.getXbox().isJustPressed(XboxInput.DPAD_RIGHT) || input.getXbox().isJustPressed(XboxInput.LS_RIGHT)) {
            selectedCol = 1;
        } else if (input.isKeyJustPressed(KeyEvent.VK_ENTER) || input.getXbox().isJustPressed(XboxInput.A)) {
            beginRebind();
        } else if (input.isKeyJustPressed(KeyEvent.VK_BACK_SPACE) || input.getXbox().isJustPressed(XboxInput.X)) {
            input.getConfig().resetToIndustryDefaults();
            input.getConfig().saveToDisk();
        }
    }

    private void beginRebind() {
        waitingForRebind = true;
        if (selectedCol == 0) {
            input.armKeyboardOrMouseCapture();
        } else {
            input.cancelCapture();
        }
    }

    // =========================================================================
    // MOUSE NAVIGATION UNTUK SELURUH MENU & OVERLAY
    // =========================================================================

    private void handleMouseClick(int mx, int my) {
        if ((currentState == GameState.MAIN_MENU || currentState == GameState.PAUSED)
                && controlsMenuOpen && !waitingForRebind) {
            handleControlsMouseClick(mx, my);
            return;
        }

        switch (currentState) {
            case MAIN_MENU:
                for (int i = 0; i < 4; i++) {
                    int by = 340 + i * 60;
                    if (mx >= 430 && mx <= 850 && my >= by && my <= by + 48) {
                        mainMenuSelected = i;
                        executeMainMenuOption(i);
                        return;
                    }
                }
                break;

            case CHAR_SELECT:
                // Klik kartu Unit Android
                for (int i = 0; i < 3; i++) {
                    int cx = 94 + i * 376;
                    if (mx >= cx && mx <= cx + 340 && my >= 92 && my <= 490) {
                        selectedUnitIndex = i;
                        charSelectDifficultyFocused = false;
                        SoundManager.getInstance().play(Sfx.UI_MOVE);
                        return;
                    }
                }
                // Klik salah satu dari 6 pill Difficulty
                Difficulty[] allDiffs = Difficulty.values();
                for (int i = 0; i < allDiffs.length; i++) {
                    int px = 110 + i * 179;
                    if (mx >= px && mx <= px + 166 && my >= 532 && my <= 564) {
                        selectedDifficulty = allDiffs[i];
                        charSelectDifficultyFocused = true;
                        SoundManager.getInstance().play(Sfx.UI_MOVE);
                        return;
                    }
                }
                // Klik tombol Deploy atau Kembali
                if (mx >= 390 && mx <= 890 && my >= 612 && my <= 660) {
                    SoundManager.getInstance().play(Sfx.UI_CONFIRM);
                    beginPrologue();
                } else if (mx >= 94 && mx <= 264 && my >= 612 && my <= 660) {
                    SoundManager.getInstance().play(Sfx.UI_MOVE);
                    currentState = GameState.MAIN_MENU;
                    input.resetAllKeys();
                }
                break;

            case PROLOGUE:
                if (mx >= 960 && mx <= 1140 && my >= 610 && my <= 652) {
                    launchOperationFromPrologue();
                } else {
                    advancePrologueSlide();
                }
                break;

            case PAUSED:
                if (mx >= 435 && mx <= 845) {
                    if (my >= 244 && my <= 286) {
                        currentState = GameState.PLAYING;
                        input.resetAllKeys();
                    } else if (my >= 298 && my <= 340) {
                        controlsMenuOpen = true;
                        controlsOpenedFromMainMenu = false;
                    } else if (my >= 352 && my <= 394) {
                        cycleDisplayMode();
                    } else if (my >= 406 && my <= 448) {
                        currentState = GameState.MAIN_MENU;
                        controlsMenuOpen = false;
                        input.resetAllKeys();
                    }
                }
                break;

            case SHOP:
                handleShopMouseClick(mx, my);
                break;

            case DIALOG:
                currentState = GameState.PLAYING;
                input.resetAllKeys();
                break;

            case DEAD:
                if (deathScreenTimer >= 0.35) {
                    int btnY = 474;
                    if (my >= btnY && my <= btnY + 48) {
                        if (mx >= 330 && mx <= 680) {
                            worldManager.confirmRespawn();
                            lastTrackedBoss = null;
                            bossTrailRatio = 1.0;
                            currentState = GameState.PLAYING;
                            input.resetAllKeys();
                        } else if (mx >= 710 && mx <= 950) {
                            SoundManager.getInstance().play(Sfx.UI_MOVE);
                            currentState = GameState.MAIN_MENU;
                            input.resetAllKeys();
                        }
                    }
                }
                break;

            case VICTORY:
                handleVictoryMouseClick(mx, my);
                break;

            default:
                break;
        }
    }

    private void handleVictoryMouseClick(int mx, int my) {
        int btnY = 542;
        if (my >= btnY && my <= btnY + 42) {
            if (mx >= 280 && mx <= 505) {
                currentState = GameState.PLAYING;
                input.resetAllKeys();
            } else if (mx >= 528 && mx <= 753) {
                currentState = GameState.MAIN_MENU;
                input.resetAllKeys();
            } else if (mx >= 776 && mx <= 1000) {
                worldManager.restartOperation();
                currentState = GameState.PLAYING;
                input.resetAllKeys();
            }
        }
    }

    private void handleShopMouseClick(int mx, int my) {
        int px = 270;
        int py = 130;
        int rowStartY = py + 115;
        int rowH = 74;

        for (int i = 0; i < 3; i++) {
            int ry = rowStartY + i * rowH;
            if (mx >= px + 30 && mx <= px + 710 && my >= ry && my <= ry + 62) {
                shopSelectedIndex = i;
                executeShopSelection(i);
                return;
            }
        }

        int closeY = rowStartY + 3 * rowH + 10;
        if (mx >= px + 260 && mx <= px + 480 && my >= closeY && my <= closeY + 40) {
            currentState = GameState.PLAYING;
            input.resetAllKeys();
        }
    }

    private void handleControlsMouseClick(int mx, int my) {
        int panelX = 220;
        int panelY = 74;
        int tableStartY = panelY + 96;
        int rowH = 42;
        GameAction[] actions = GameAction.values();

        for (int i = 0; i < actions.length; i++) {
            int ry = tableStartY + i * rowH;
            if (my >= ry && my <= ry + rowH - 4) {
                if (mx >= panelX + 310 && mx <= panelX + 560) {
                    selectedRow = i;
                    selectedCol = 0;
                    beginRebind();
                    return;
                } else if (mx >= panelX + 580 && mx <= panelX + 810) {
                    selectedRow = i;
                    selectedCol = 1;
                    beginRebind();
                    return;
                }
            }
        }

        int btnY = tableStartY + actions.length * rowH + 14;
        if (my >= btnY && my <= btnY + 36) {
            if (mx >= panelX + 30 && mx <= panelX + 270) {
                input.getConfig().resetToIndustryDefaults();
                input.getConfig().saveToDisk();
            } else if (mx >= panelX + 610 && mx <= panelX + 810) {
                controlsMenuOpen = false;
            }
        }
    }

    // =========================================================================
    // RENDERING PIPELINE
    // =========================================================================

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();

        // Hitung skala 16:9 presisi & letterbox agar pas di Windowed, Borderless, maupun Fullscreen
        int panelW = getWidth();
        int panelH = getHeight();
        renderScale = Math.min((double) panelW / SCREEN_WIDTH, (double) panelH / SCREEN_HEIGHT);
        if (renderScale <= 0.0) {
            renderScale = 1.0;
        }
        double scaledW = SCREEN_WIDTH * renderScale;
        double scaledH = SCREEN_HEIGHT * renderScale;
        renderOffsetX = (panelW - scaledW) * 0.5;
        renderOffsetY = (panelH - scaledH) * 0.5;

        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, panelW, panelH);

        g2.translate(renderOffsetX, renderOffsetY);
        g2.scale(renderScale, renderScale);
        g2.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        g2.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
        );
        g2.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_OFF
        );
        g2.setRenderingHint(
            RenderingHints.KEY_TEXT_ANTIALIASING,
            RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        );

        if (currentState == GameState.MAIN_MENU) {
            menuRenderer.renderMainMenu(g2, SCREEN_WIDTH, SCREEN_HEIGHT, uiAnimTimer,
                mainMenuSelected, input.getXbox().isConnected(), getScreenModeLabel());
            if (controlsMenuOpen) {
                drawControlsOverlay(g2);
            }
            g2.dispose();
            return;
        }

        if (currentState == GameState.CHAR_SELECT) {
            menuRenderer.renderCharSelect(g2, SCREEN_WIDTH, SCREEN_HEIGHT, uiAnimTimer,
                selectedUnitIndex, selectedDifficulty, charSelectDifficultyFocused);
            g2.dispose();
            return;
        }

        if (currentState == GameState.PROLOGUE) {
            menuRenderer.renderPrologue(g2, SCREEN_WIDTH, SCREEN_HEIGHT, uiAnimTimer,
                prologueSlideIndex, (int) prologueCharProgress, selectedUnitIndex);
            g2.dispose();
            return;
        }

        // Gameplay & In-Game Overlays
        ControlConfig cfg = input.getConfig();
        String interactKey = input.getXbox().isConnected()
            ? cfg.getXboxLabel(GameAction.INTERACT)
            : cfg.getShortKeyboardLabel(GameAction.INTERACT);

        worldManager.render(g2, interactKey);
        drawHud(g2);
        drawBossHealthBar(g2);
        worldManager.renderTransitionOverlay(g2, SCREEN_WIDTH, SCREEN_HEIGHT);

        if (currentState == GameState.DEAD) {
            drawDeathOverlay(g2);
        } else if (currentState == GameState.VICTORY) {
            drawVictoryOverlay(g2);
        } else if (currentState == GameState.DIALOG) {
            drawDialogOverlay(g2, interactKey);
        } else if (currentState == GameState.SHOP) {
            drawShopOverlay(g2);
        } else if (currentState == GameState.PAUSED) {
            if (controlsMenuOpen) {
                drawControlsOverlay(g2);
            } else {
                drawPauseOverlay(g2);
            }
        }

        g2.dispose();
    }

    private void drawBossHealthBar(Graphics2D g2) {
        Boss boss = worldManager.getActiveBoss();
        if (boss == null || !boss.isAlive()) {
            return;
        }

        boolean isFinalBoss = (boss instanceof FinalBossVex);
        int barW = isFinalBoss ? 780 : 700;
        int barH = isFinalBoss ? 22 : 20;
        int bx = (SCREEN_WIDTH - barW) / 2;
        int by = SCREEN_HEIGHT - 64;

        g2.setColor(new Color(9, 13, 24, 232));
        g2.fillRect(bx - 16, by - 34, barW + 32, 68);
        g2.setColor(boss.getPhase() == 2 ? AMBER_ACCENT : (isFinalBoss ? RED_ACCENT : new Color(148, 163, 184)));
        g2.drawRect(bx - 16, by - 34, barW + 32, 68);

        g2.setFont(new Font("Consolas", Font.BOLD, 15));
        g2.setColor(boss.getPhase() == 2 ? AMBER_ACCENT : TEXT_LIGHT);
        String phaseTag = "";
        if (boss.getPhase() == 2) {
            phaseTag = isFinalBoss ? "  [PHASE 2: SOVEREIGN OVERDRIVE]" : "  [OVERDRIVE]";
        } else if (isFinalBoss) {
            phaseTag = "  [PHASE 1]";
        }
        g2.drawString(boss.getBossTitle() + phaseTag, bx, by - 12);

        String hpText = boss.getHp() + " / " + boss.getMaxHp();
        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(AMBER_ACCENT);
        g2.drawString(hpText, bx + barW - hpText.length() * 8, by - 12);

        g2.setColor(new Color(30, 20, 32));
        g2.fillRect(bx, by, barW, barH);

        int trailW = (int) Math.round(barW * Math.max(0.0, Math.min(1.0, bossTrailRatio)));
        g2.setColor(new Color(245, 158, 11));
        g2.fillRect(bx, by, trailW, barH);

        double hpRatio = Math.max(0.0, Math.min(1.0, (double) boss.getHp() / boss.getMaxHp()));
        int fillW = (int) Math.round(barW * hpRatio);
        g2.setColor(boss.getPhase() == 2 ? new Color(220, 38, 38) : new Color(185, 28, 28));
        g2.fillRect(bx, by, fillW, barH);

        g2.setColor(new Color(254, 202, 202, 120));
        g2.fillRect(bx, by, fillW, 4);
        int phaseMarkerX = bx + (int) Math.round(barW * boss.getPhase2ThresholdRatio()) - 1;
        g2.setColor(new Color(250, 204, 21, 195));
        g2.fillRect(phaseMarkerX, by, 2, barH);

        g2.setColor(new Color(248, 113, 113));
        g2.drawRect(bx, by, barW - 1, barH - 1);
    }

    private void drawDeathOverlay(Graphics2D g2) {
        double fade = Math.min(1.0, deathScreenTimer / 0.50);

        // Gelap-merah dramatis menyeluruh (Cyberpunk Signal Lost / Wasted feel)
        g2.setColor(new Color(14, 4, 8, (int) (205 * fade)));
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        // Vignette merah di tepi atas & bawah
        int edgeAlpha = (int) (95 * fade);
        g2.setColor(new Color(185, 28, 28, edgeAlpha));
        g2.fillRect(0, 0, SCREEN_WIDTH, 44);
        g2.fillRect(0, SCREEN_HEIGHT - 44, SCREEN_WIDTH, 44);

        // Pita tengah sinematik
        int bandY = 196;
        int bandH = 248;
        g2.setColor(new Color(10, 14, 24, (int) (242 * fade)));
        g2.fillRect(0, bandY, SCREEN_WIDTH, bandH);
        g2.setColor(new Color(239, 68, 68, (int) (240 * fade)));
        g2.fillRect(0, bandY, SCREEN_WIDTH, 3);
        g2.fillRect(0, bandY + bandH - 3, SCREEN_WIDTH, 3);

        // Judul Utama: SIGNAL LOST
        int titleAlpha = (int) (255 * fade);
        g2.setFont(new Font("Consolas", Font.BOLD, 74));
        g2.setColor(new Color(90, 12, 18, titleAlpha));
        g2.drawString("SIGNAL LOST", 412, 294);
        g2.setColor(new Color(239, 68, 68, titleAlpha));
        g2.drawString("SIGNAL LOST", 408, 290);

        g2.setFont(new Font("Consolas", Font.BOLD, 16));
        g2.setColor(new Color(250, 204, 21, titleAlpha));
        String subDead = "//  NEURAL UPLINK SEVERED  —  DIFFICULTY: " + worldManager.getCurrentDifficulty().getDisplayName() + "  //";
        int sdW = g2.getFontMetrics().stringWidth(subDead);
        g2.drawString(subDead, (SCREEN_WIDTH - sdW) / 2, 326);

        // Informasi penyebab kematian & status Data Core SP
        g2.setFont(new Font("Consolas", Font.PLAIN, 15));
        g2.setColor(new Color(226, 232, 240, titleAlpha));
        String cause = worldManager.getLastDeathCause();
        g2.drawString(cause, Math.max(80, (SCREEN_WIDTH - cause.length() * 9) / 2), 372);

        g2.setFont(new Font("Consolas", Font.BOLD, 15));
        g2.setColor(new Color(251, 146, 60, titleAlpha));
        String spStatus = worldManager.getLastDeathSpStatus();
        g2.drawString(spStatus, Math.max(80, (SCREEN_WIDTH - spStatus.length() * 9) / 2), 404);

        // Tombol Respawn & Main Menu (muncul halus setelah 0,30 dtk)
        if (deathScreenTimer >= 0.30) {
            int btnY = 474;
            boolean respawnSel = (deathSelectedBtn == 0);
            boolean menuSel = (deathSelectedBtn == 1);

            g2.setColor(respawnSel ? new Color(15, 118, 110) : new Color(22, 34, 54));
            g2.fillRect(330, btnY, 350, 48);
            g2.setColor(respawnSel ? CYAN_ACCENT : new Color(71, 85, 105));
            g2.drawRect(330, btnY, 349, 47);
            if (respawnSel) {
                g2.setColor(AMBER_ACCENT);
                g2.fillRect(330, btnY, 6, 48);
            }
            g2.setFont(new Font("Consolas", Font.BOLD, 15));
            g2.setColor(respawnSel ? AMBER_ACCENT : TEXT_LIGHT);
            g2.drawString("[ENTER / A] RESPAWN (SEKTOR " + worldManager.getCheckpointMapId() + ")", 354, btnY + 30);

            g2.setColor(menuSel ? new Color(75, 28, 38) : new Color(22, 34, 54));
            g2.fillRect(710, btnY, 240, 48);
            g2.setColor(menuSel ? RED_ACCENT : new Color(71, 85, 105));
            g2.drawRect(710, btnY, 239, 47);
            g2.setColor(menuSel ? AMBER_ACCENT : TEXT_LIGHT);
            g2.drawString("[M / B] MAIN MENU", 752, btnY + 30);

            g2.setFont(new Font("Consolas", Font.PLAIN, 12));
            g2.setColor(TEXT_MUTED);
            g2.drawString("Klik tombol atau gunakan [A/D / ENTER / A] untuk melanjutkan operasi", 408, btnY + 76);
        }
    }

    private void drawVictoryOverlay(Graphics2D g2) {
        PlayableCharacter player = worldManager.getPlayer();
        g2.setColor(new Color(4, 10, 22, 218));
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        int px = 240;
        int py = 96;
        int pw = 800;
        int ph = 524;

        g2.setColor(new Color(12, 22, 40, 248));
        g2.fillRect(px, py, pw, ph);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(px, py, pw, ph);
        g2.fillRect(px, py, pw, 6);

        g2.setFont(new Font("Consolas", Font.BOLD, 34));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("OPERATION ACCOMPLISHED", px + 190, py + 62);

        g2.setFont(new Font("Consolas", Font.BOLD, 16));
        g2.setColor(AMBER_ACCENT);
        g2.drawString("PROTOCOL: SKYLINE  —  INTI ENERGI STRATOS-01 BERHASIL DIAMANKAN", px + 98, py + 94);

        g2.setFont(new Font("Consolas", Font.PLAIN, 14));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("Mech SOVEREIGN milik Komandan Vex berhasil dilumpuhkan di Ruang Kendali Utama.", px + 60, py + 140);
        g2.drawString("Jaringan pertahanan sindikat Red Eclipse diputus dan kota melayang Stratos-01", px + 60, py + 162);
        g2.drawString("kini kembali stabil di bawah kendali Markas Pusat.", px + 60, py + 184);

        g2.setColor(new Color(18, 30, 52));
        g2.fillRect(px + 60, py + 214, pw - 120, 178);
        g2.setColor(new Color(51, 65, 85));
        g2.drawRect(px + 60, py + 214, pw - 120, 178);

        g2.setFont(new Font("Consolas", Font.BOLD, 15));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("LAPORAN UNIT OPERASIONAL", px + 84, py + 244);

        if (player != null) {
            g2.setFont(new Font("Consolas", Font.PLAIN, 14));
            g2.setColor(TEXT_LIGHT);
            g2.drawString("Unit / Mode      : " + player.getUnitName() + " [" + player.getRoleName() + "]  |  "
                + worldManager.getCurrentDifficulty().getDisplayName(), px + 84, py + 278);
            g2.drawString("Statistik Akhir  : Max HP " + player.getMaxHp() + " (Lv" + player.getHpUpgradeLv()
                + ")  |  ATK " + player.getAttackDamage() + " (Lv" + player.getAtkUpgradeLv()
                + ")  |  Kit Cap " + player.getMaxRepairKits(), px + 84, py + 306);
            g2.drawString("Sisa Skill Point : " + player.getSkillPoints() + " SP", px + 84, py + 334);
        }

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(GREEN_XBOX);
        String bosses = "Target Dilumpuhkan: "
            + (worldManager.isWardenDefeated() ? "[WARDEN-02] " : "")
            + (worldManager.isValkyrieDefeated() ? "[VALKYRIE-07] " : "")
            + "[KOMANDAN VEX]";
        g2.drawString(bosses, px + 84, py + 368);

        // 3 Tombol Aksi
        int btnY = 542;
        drawActionButton(g2, 280, btnY, 225, 42, "[ENTER / A] Jelajah Bebas", new Color(15, 118, 110), CYAN_ACCENT);
        drawActionButton(g2, 528, btnY, 225, 42, "[M / B] Main Menu", new Color(30, 41, 59), TEXT_MUTED);
        drawActionButton(g2, 776, btnY, 224, 42, "[R / X] Mulai Ulang", new Color(30, 41, 59), AMBER_ACCENT);
    }

    private void drawActionButton(Graphics2D g2, int x, int y, int w, int h, String label, Color bg, Color border) {
        g2.setColor(bg);
        g2.fillRect(x, y, w, h);
        g2.setColor(border);
        g2.drawRect(x, y, w - 1, h - 1);
        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(TEXT_LIGHT);
        int tw = label.length() * 8;
        g2.drawString(label, x + Math.max(8, (w - tw) / 2), y + 26);
    }

    private void drawHud(Graphics2D g2) {
        PlayableCharacter player = worldManager.getPlayer();
        if (player == null) {
            return;
        }
        ControlConfig cfg = input.getConfig();
        boolean xboxConnected = input.getXbox().isConnected();

        // HUD Kiri Atas
        g2.setColor(new Color(11, 18, 33, 215));
        g2.fillRect(18, 18, 360, 138);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(18, 18, 360, 138);

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(TEXT_LIGHT);
        g2.drawString(player.getUnitName() + " [" + player.getRoleName() + "]  |  " + currentFps + " FPS", 30, 38);

        drawBar(g2, 30, 48, 220, 14, (double) player.getHp() / player.getMaxHp(),
            new Color(220, 38, 38), "HP " + player.getHp() + "/" + player.getMaxHp());
        drawBar(g2, 30, 68, 220, 11, player.getStamina() / player.getMaxStamina(),
            new Color(234, 179, 8), "STA " + (int) player.getStamina());
        drawBar(g2, 30, 85, 220, 12, (double) player.getEnergy() / PlayableCharacter.MAX_ENERGY,
            new Color(14, 165, 233), "ENG " + player.getEnergy() + "/100");

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(new Color(52, 211, 153));
        String healKey = xboxConnected ? cfg.getXboxLabel(GameAction.HEAL) : cfg.getShortKeyboardLabel(GameAction.HEAL);
        g2.drawString("REPAIR KIT [" + healKey + "]: " + player.getRepairKitCount() + "/" + player.getMaxRepairKits(), 30, 118);

        g2.setColor(new Color(125, 211, 252));
        String skillKey = xboxConnected ? cfg.getXboxLabel(GameAction.SKILL) : cfg.getShortKeyboardLabel(GameAction.SKILL);
        g2.drawString("SKILL [" + skillKey + "]: " + player.getSkillName() + " (" + player.getSkillEnergyCost() + " ENG)", 30, 138);

        if (player.hasCounterBuff()) {
            g2.setColor(new Color(11, 18, 33, 225));
            g2.fillRect(18, 162, 232, 26);
            g2.setColor(AMBER_ACCENT);
            g2.drawRect(18, 162, 232, 26);
            g2.setFont(new Font("Consolas", Font.BOLD, 12));
            g2.drawString("COUNTER READY (+30% DMG)", 30, 179);
        }

        // HUD Kanan Atas (Sektor, SP, Objektif Misi, & Kontrol Singkat)
        DroppedPoint dp = worldManager.getActiveDroppedPoint();
        int rightBoxH = (dp != null) ? 116 : 98;
        g2.setColor(new Color(11, 18, 33, 215));
        g2.fillRect(770, 18, 492, rightBoxH);
        g2.setColor(new Color(71, 85, 105));
        g2.drawRect(770, 18, 492, rightBoxH);

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(CYAN_ACCENT);
        g2.drawString(worldManager.getCurrentMap().getSectorName(), 786, 40);

        g2.setFont(new Font("Consolas", Font.BOLD, 11));
        boolean audioMuted = SoundManager.getInstance().isMuted();
        g2.setColor(audioMuted ? RED_ACCENT : (xboxConnected ? GREEN_XBOX : TEXT_MUTED));
        g2.drawString(audioMuted ? "[F2: MUTED]" : (xboxConnected ? "[XBOX PAD: ON]" : "[F2: AUDIO ON]"), 1146, 40);

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(AMBER_ACCENT);
        g2.drawString("SKILL POINTS: " + player.getSkillPoints() + " SP (HP" + player.getHpUpgradeLv()
            + "/ATK" + player.getAtkUpgradeLv() + ")", 786, 60);

        Difficulty diff = worldManager.getCurrentDifficulty();
        String diffBadge = "[" + diff.getDisplayName() + "]";
        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(diff.getBadgeColor());
        int diffW = g2.getFontMetrics().stringWidth(diffBadge);
        g2.drawString(diffBadge, 1250 - diffW, 60);

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("OBJEKTIF: " + worldManager.getCurrentObjectiveText(), 786, 80);

        g2.setFont(new Font("Consolas", Font.PLAIN, 11));
        g2.setColor(TEXT_MUTED);
        if (xboxConnected) {
            g2.drawString(String.format("PAD: [%s] Atk | [%s] Skill | [%s] Dodge | [%s] Interact | [START] Pause",
                cfg.getXboxLabel(GameAction.ATTACK), cfg.getXboxLabel(GameAction.SKILL),
                cfg.getXboxLabel(GameAction.DODGE), cfg.getXboxLabel(GameAction.INTERACT)), 786, 98);
        } else {
            g2.drawString(String.format("CTRL: [%s] Atk | [%s] Skill | [%s] Dodge | [W+ATK] Anti-Air | [ESC] Pause",
                cfg.getShortKeyboardLabel(GameAction.ATTACK), cfg.getShortKeyboardLabel(GameAction.SKILL),
                cfg.getShortKeyboardLabel(GameAction.DODGE)), 786, 98);
        }

        if (dp != null) {
            g2.setFont(new Font("Consolas", Font.BOLD, 12));
            g2.setColor(new Color(251, 146, 60));
            g2.drawString("DATA CORE JATUH: " + dp.getAmount() + " SP di Sektor " + dp.getMapId() + " (Ambil!)", 786, 122);
        }

        if (worldManager.hasActiveNotification()) {
            String msg = worldManager.getNotificationText();
            int boxW = Math.max(460, msg.length() * 9 + 40);
            int boxX = (SCREEN_WIDTH - boxW) / 2;
            g2.setColor(new Color(11, 18, 33, 232));
            g2.fillRect(boxX, 136, boxW, 34);
            g2.setColor(CYAN_ACCENT);
            g2.drawRect(boxX, 136, boxW, 34);
            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            g2.setColor(TEXT_LIGHT);
            g2.drawString(msg, boxX + 20, 158);
        }
    }

    private void drawDialogOverlay(Graphics2D g2, String interactKey) {
        int bx = 140;
        int by = 486;
        int bw = 1000;
        int bh = 190;

        g2.setColor(new Color(9, 15, 29, 240));
        g2.fillRect(bx, by, bw, bh);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(bx, by, bw, bh);
        g2.fillRect(bx, by, 8, bh);

        g2.setFont(new Font("Consolas", Font.BOLD, 18));
        g2.setColor(AMBER_ACCENT);
        g2.drawString(activeDialogSpeaker, bx + 28, by + 36);

        g2.setFont(new Font("Consolas", Font.PLAIN, 15));
        g2.setColor(TEXT_LIGHT);
        List<String> lines = wrapText(activeDialogText, 92);
        int ly = by + 70;
        for (String line : lines) {
            g2.drawString(line, bx + 28, ly);
            ly += 24;
        }

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("[" + interactKey + " / ENTER / A / Klik] Lanjutkan", bx + bw - 310, by + bh - 18);
    }

    private void drawShopOverlay(Graphics2D g2) {
        PlayableCharacter player = worldManager.getPlayer();
        if (player == null) return;

        g2.setColor(new Color(0, 0, 0, 185));
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        int px = 270;
        int py = 130;
        int pw = 740;
        int ph = 460;

        g2.setColor(new Color(13, 21, 38, 248));
        g2.fillRect(px, py, pw, ph);
        g2.setColor(new Color(52, 211, 153));
        g2.drawRect(px, py, pw, ph);

        g2.setFont(new Font("Consolas", Font.BOLD, 24));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("TECH-MERCHANT UPGRADE TERMINAL", px + 30, py + 44);

        g2.setFont(new Font("Consolas", Font.BOLD, 16));
        g2.setColor(AMBER_ACCENT);
        g2.drawString("SALDO: " + player.getSkillPoints() + " SP", px + 545, py + 44);

        g2.setFont(new Font("Consolas", Font.PLAIN, 13));
        g2.setColor(TEXT_MUTED);
        g2.drawString("Unit: " + player.getUnitName() + "  |  HP: " + player.getMaxHp()
            + "  |  ATK: " + player.getAttackDamage() + "  |  Repair Kit Cap: " + player.getMaxRepairKits(),
            px + 30, py + 74);

        int rowStartY = py + 115;
        int rowH = 74;

        String[] titles = {
            "CHASSIS ARMOR (+30 Max HP)",
            "WEAPON OVERCLOCK (+5 Attack Power)",
            "REPAIR KIT EXPANSION (+1 Slot & Full Refill)"
        };
        String[] progress = {
            "Lv " + player.getHpUpgradeLv() + " / " + PlayableCharacter.MAX_UPGRADE_LEVEL,
            "Lv " + player.getAtkUpgradeLv() + " / " + PlayableCharacter.MAX_UPGRADE_LEVEL,
            player.getMaxRepairKits() + " / " + PlayableCharacter.MAX_REPAIR_KIT_CAP + " Slot"
        };
        int[] costs = {
            player.getNextHpUpgradeCost(),
            player.getNextAtkUpgradeCost(),
            player.getNextKitUpgradeCost()
        };

        for (int i = 0; i < 3; i++) {
            int ry = rowStartY + i * rowH;
            boolean sel = (shopSelectedIndex == i);
            boolean canAfford = costs[i] >= 0 && player.getSkillPoints() >= costs[i];

            g2.setColor(sel ? new Color(22, 42, 68) : new Color(18, 28, 48));
            g2.fillRect(px + 30, ry, pw - 60, 62);
            g2.setColor(sel ? CYAN_ACCENT : new Color(51, 65, 85));
            g2.drawRect(px + 30, ry, pw - 60, 62);

            g2.setFont(new Font("Consolas", Font.BOLD, 16));
            g2.setColor(sel ? AMBER_ACCENT : TEXT_LIGHT);
            g2.drawString(titles[i], px + 48, ry + 28);

            g2.setFont(new Font("Consolas", Font.PLAIN, 13));
            g2.setColor(TEXT_MUTED);
            g2.drawString("Status Saat Ini: " + progress[i], px + 48, ry + 50);

            String costLabel = (costs[i] < 0) ? "MAXED" : (costs[i] + " SP");
            g2.setFont(new Font("Consolas", Font.BOLD, 17));
            g2.setColor(costs[i] < 0 ? CYAN_ACCENT : (canAfford ? GREEN_XBOX : RED_ACCENT));
            g2.drawString(costLabel, px + pw - 145, ry + 38);
        }

        int closeY = rowStartY + 3 * rowH + 10;
        boolean closeSel = (shopSelectedIndex == 3);
        g2.setColor(closeSel ? new Color(15, 118, 110) : new Color(30, 41, 59));
        g2.fillRect(px + 260, closeY, 220, 40);
        g2.setColor(closeSel ? CYAN_ACCENT : new Color(100, 116, 139));
        g2.drawRect(px + 260, closeY, 220, 40);
        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("[ESC / B] Tutup Terminal", px + 276, closeY + 25);

        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(shopFeedbackColor);
        g2.drawString(shopFeedback, px + 30, py + ph - 22);
    }

    private List<String> wrapText(String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            if (current.length() + w.length() + 1 > maxChars) {
                lines.add(current.toString());
                current = new StringBuilder(w);
            } else {
                if (current.length() > 0) current.append(' ');
                current.append(w);
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    private void drawPauseOverlay(Graphics2D g2) {
        g2.setColor(new Color(0, 0, 0, 180));
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        int bx = 390;
        int by = 160;
        int bw = 500;
        int bh = 384;

        g2.setColor(new Color(15, 23, 42, 245));
        g2.fillRect(bx, by, bw, bh);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(bx, by, bw, bh);

        g2.setFont(new Font("Consolas", Font.BOLD, 28));
        g2.setColor(RED_ACCENT);
        g2.drawString("OPERATION PAUSED", bx + 115, by + 52);

        drawActionButton(g2, 435, 244, 410, 42, "[ESC / ENTER / A]  Resume Operation", new Color(15, 118, 110), CYAN_ACCENT);
        drawActionButton(g2, 435, 298, 410, 42, "[C / F1 / Y]  Custom Control Mapping", new Color(30, 41, 59), AMBER_ACCENT);
        drawActionButton(g2, 435, 352, 410, 42, "[V / F11]  Mode: " + getScreenModeLabel(), new Color(24, 38, 66), CYAN_ACCENT);
        drawActionButton(g2, 435, 406, 410, 42, "[M / BACK]  Kembali ke Main Menu", new Color(45, 24, 34), RED_ACCENT);

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        SoundManager sm = SoundManager.getInstance();
        Difficulty curDiff = worldManager.getCurrentDifficulty();
        g2.setColor(curDiff.getBadgeColor());
        String diffInfo = "DIFFICULTY: " + curDiff.getDisplayName()
            + "  |  [F2] Audio: " + (sm.isMuted() ? "MUTE" : "ON")
            + "  |  [F3] BGM: " + (sm.isBgmEnabled() ? "ON" : "OFF");
        int diW = g2.getFontMetrics().stringWidth(diffInfo);
        g2.drawString(diffInfo, bx + (bw - diW) / 2, by + 328);

        g2.setFont(new Font("Consolas", Font.PLAIN, 12));
        g2.setColor(input.getXbox().isConnected() ? GREEN_XBOX : TEXT_MUTED);
        g2.drawString(input.getXbox().isConnected()
            ? "Xbox Controller Terdeteksi & Aktif (XInput)"
            : "Xbox Controller Tidak Terdeteksi (Hubungkan kapan saja)", bx + 78, by + 354);
    }

    private void drawControlsOverlay(Graphics2D g2) {
        g2.setColor(new Color(0, 0, 0, 198));
        g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

        int px = 220;
        int py = 74;
        int pw = 840;
        int ph = 584;

        g2.setColor(new Color(13, 21, 38, 248));
        g2.fillRect(px, py, pw, ph);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(px, py, pw, ph);

        g2.setFont(new Font("Consolas", Font.BOLD, 22));
        g2.setColor(TEXT_LIGHT);
        g2.drawString("CUSTOM CONTROL MAPPING (KEYBOARD/MOUSE & XBOX)", px + 30, py + 38);

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(input.getXbox().isConnected() ? GREEN_XBOX : TEXT_MUTED);
        g2.drawString(input.getXbox().isConnected() ? "XBOX: CONNECTED" : "XBOX: DISCONNECTED", px + 660, py + 36);

        g2.setFont(new Font("Consolas", Font.PLAIN, 12));
        g2.setColor(TEXT_MUTED);
        g2.drawString("Pilih baris & kolom (WASD/Panah/D-Pad/Klik), tekan [ENTER/A] lalu tekan tombol baru.", px + 30, py + 62);

        int headerY = py + 86;
        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.setColor(CYAN_ACCENT);
        g2.drawString("ACTION", px + 36, headerY);
        g2.drawString("KEYBOARD / MOUSE", px + 320, headerY);
        g2.drawString("XBOX CONTROLLER", px + 590, headerY);

        ControlConfig cfg = input.getConfig();
        GameAction[] actions = GameAction.values();
        int tableStartY = py + 96;
        int rowH = 42;

        for (int i = 0; i < actions.length; i++) {
            GameAction act = actions[i];
            int ry = tableStartY + i * rowH;
            boolean rowSelected = (i == selectedRow);

            g2.setColor(rowSelected ? new Color(24, 38, 66) : new Color(17, 27, 48));
            g2.fillRect(px + 26, ry, pw - 52, rowH - 4);

            g2.setFont(new Font("Consolas", Font.BOLD, 14));
            g2.setColor(rowSelected ? AMBER_ACCENT : TEXT_LIGHT);
            g2.drawString(act.getDisplayName(), px + 36, ry + 24);

            boolean kbSelected = rowSelected && selectedCol == 0;
            boolean kbListening = kbSelected && waitingForRebind;
            g2.setColor(kbListening ? new Color(180, 83, 9)
                      : (kbSelected ? new Color(15, 118, 110) : new Color(30, 41, 59)));
            g2.fillRect(px + 310, ry + 4, 250, rowH - 12);
            g2.setColor(kbSelected ? CYAN_ACCENT : new Color(71, 85, 105));
            g2.drawRect(px + 310, ry + 4, 250, rowH - 12);

            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            g2.setColor(kbListening ? AMBER_ACCENT : TEXT_LIGHT);
            String kbText = kbListening ? "PRESS KEY / MOUSE..." : cfg.getKeyboardLabel(act);
            g2.drawString(kbText, px + 324, ry + 23);

            boolean xbSelected = rowSelected && selectedCol == 1;
            boolean xbListening = xbSelected && waitingForRebind;
            g2.setColor(xbListening ? new Color(180, 83, 9)
                      : (xbSelected ? new Color(21, 128, 61) : new Color(30, 41, 59)));
            g2.fillRect(px + 580, ry + 4, 230, rowH - 12);
            g2.setColor(xbSelected ? GREEN_XBOX : new Color(71, 85, 105));
            g2.drawRect(px + 580, ry + 4, 230, rowH - 12);

            g2.setColor(xbListening ? AMBER_ACCENT : TEXT_LIGHT);
            String xbText = xbListening ? "PRESS XBOX BUTTON..." : cfg.getXboxLabel(act);
            g2.drawString(xbText, px + 594, ry + 23);
        }

        int btnY = tableStartY + actions.length * rowH + 14;
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(px + 30, btnY, 240, 36);
        g2.setColor(AMBER_ACCENT);
        g2.drawRect(px + 30, btnY, 240, 36);
        g2.setFont(new Font("Consolas", Font.BOLD, 13));
        g2.drawString("[BACKSPACE / X] Reset Default", px + 44, btnY + 22);

        String backText = controlsOpenedFromMainMenu ? "[ESC / B] Menu" : "[ESC / B] Back";
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(px + 610, btnY, 200, 36);
        g2.setColor(CYAN_ACCENT);
        g2.drawRect(px + 610, btnY, 200, 36);
        g2.drawString(backText, px + 650, btnY + 22);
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