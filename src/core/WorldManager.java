package core;

import core.SoundManager.Sfx;
import entity.Hazard;
import entity.Interactable;
import entity.combat.Projectile;
import entity.enemy.Boss;
import entity.enemy.Drone;
import entity.enemy.Enemy;
import entity.enemy.FinalBossVex;
import entity.enemy.PatrolAndroid;
import entity.enemy.Turret;
import entity.enemy.ValkyrieBoss;
import entity.enemy.WardenBoss;
import entity.npc.CommanderNPC;
import entity.npc.TechMerchantNPC;
import entity.player.CyberVanguard;
import entity.player.NeonPhantom;
import entity.player.PlayableCharacter;
import entity.player.TechnoArcanist;
import world.Checkpoint;
import world.ControlConsole;
import world.DroppedPoint;
import world.EnergyBarrier;
import world.FogGate;
import world.GameMap;
import world.LaserTrap;
import world.MovingPlatform;
import world.Platform;
import world.SecurityGate;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class WorldManager implements WorldContext {

    private enum TransitionPhase {
        NONE,
        FADE_OUT,
        HOLD,
        FADE_IN
    }

    private static final double TRANSITION_FADE_OUT = 0.34;
    private static final double TRANSITION_HOLD = 0.85;
    private static final double TRANSITION_FADE_IN = 0.44;

    private static class FloatingText {
        double x, y, life, maxLife;
        String text;
        Color color;

        FloatingText(double x, double y, String text, Color color, double life) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
            this.life = life;
            this.maxLife = life;
        }
    }

    private final Map<Integer, GameMap> maps = new HashMap<>();
    private final List<Checkpoint> allCheckpoints = new ArrayList<>();
    private GameMap currentMap;
    private PlayableCharacter player;
    private final Camera camera;

    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<FloatingText> floatingTexts = new ArrayList<>();

    // Soulslike Loop State
    private int checkpointMapId = 1;
    private double checkpointSpawnX = 110.0;
    private double checkpointSpawnY = 524.0;
    private DroppedPoint activeDroppedPoint = null;
    private Interactable nearestInteractable = null;

    // Gerbang, Barrier Arena, Konsol, & Referensi Boss
    private SecurityGate map1Gate;
    private SecurityGate map3ShortcutGate;

    private WardenBoss wardenBoss;
    private EnergyBarrier wardenEntryBarrier;
    private EnergyBarrier wardenExitBarrier;

    private ValkyrieBoss valkyrieBoss;
    private EnergyBarrier valkyrieEntryBarrier;
    private EnergyBarrier valkyrieExitBarrier;

    private FogGate map4FogGate;
    private EnergyBarrier vexConsoleBarrier;
    private FinalBossVex finalBossVex;
    private ControlConsole controlConsole;

    private Boss activeBoss = null;

    // Flag Permanen Dunia
    private boolean map1GateUnlocked = false;
    private boolean map3ShortcutUnlocked = false;
    private boolean wardenDefeated = false;
    private boolean valkyrieDefeated = false;
    private boolean finalBossDefeated = false;
    private boolean inBossFight = false;

    // Sinyal transisi UI ke GamePanel
    private boolean dialogRequested = false;
    private String pendingDialogSpeaker = "";
    private String pendingDialogText = "";
    private boolean shopRequested = false;
    private boolean victoryRequested = false;
    private boolean deathScreenRequested = false;
    private String lastDeathCause = "";
    private String lastDeathSpStatus = "";

    // State Transisi Sinematik Antar Stage
    private TransitionPhase transitionPhase = TransitionPhase.NONE;
    private double transitionTimer = 0.0;
    private int pendingMapId = 1;
    private double pendingSpawnX = 110.0;
    private double pendingSpawnY = 524.0;
    private String transitionCode = "";
    private String transitionName = "";
    private String transitionSubtitle = "";
    private Color transitionAccent = new Color(45, 212, 191);

    private Difficulty currentDifficulty = Difficulty.NORMAL;

    private double portalCooldown = 0.0;
    private double hitstopTimer = 0.0;

    private String notificationText = "";
    private double notificationTimer = 0.0;

    public WorldManager(Camera camera) {
        this.camera = camera;
        buildAllFourMaps();
        this.currentMap = maps.get(1);
        this.camera.setMapBounds(currentMap.getWidth(), currentMap.getHeight());
        syncActiveCheckpointVisuals();
    }

    public void setPlayer(PlayableCharacter player) {
        this.player = player;
        loadMap(checkpointMapId, checkpointSpawnX, checkpointSpawnY, false);
    }

    public void startNewOperation(int unitIndex) {
        startNewOperation(unitIndex, this.currentDifficulty);
    }

    public void startNewOperation(int unitIndex, Difficulty difficulty) {
        this.currentDifficulty = (difficulty != null) ? difficulty : Difficulty.NORMAL;

        map1GateUnlocked = false;
        map3ShortcutUnlocked = false;
        wardenDefeated = false;
        valkyrieDefeated = false;
        finalBossDefeated = false;
        inBossFight = false;
        activeBoss = null;
        activeDroppedPoint = null;
        nearestInteractable = null;
        dialogRequested = false;
        shopRequested = false;
        victoryRequested = false;
        deathScreenRequested = false;
        lastDeathCause = "";
        lastDeathSpStatus = "";
        projectiles.clear();
        floatingTexts.clear();

        checkpointMapId = 1;
        buildAllFourMaps();
        for (GameMap m : maps.values()) {
            m.applyDifficulty(this.currentDifficulty);
        }
        syncActiveCheckpointVisuals();

        PlayableCharacter freshUnit;
        switch (unitIndex) {
            case 1: freshUnit = new TechnoArcanist(checkpointSpawnX, checkpointSpawnY); break;
            case 2: freshUnit = new NeonPhantom(checkpointSpawnX, checkpointSpawnY); break;
            default: freshUnit = new CyberVanguard(checkpointSpawnX, checkpointSpawnY); break;
        }
        freshUnit.setDifficulty(this.currentDifficulty);
        setPlayer(freshUnit);
        startIntroTitleCard(maps.get(1));
    }

    public void restartOperation() {
        int currentUnitIndex = 0;
        if (player instanceof TechnoArcanist) currentUnitIndex = 1;
        else if (player instanceof NeonPhantom) currentUnitIndex = 2;
        startNewOperation(currentUnitIndex, this.currentDifficulty);
        showNotification("OPERASI DIMULAI ULANG [" + currentDifficulty.getDisplayName() + "]");
    }

    public Difficulty getCurrentDifficulty() {
        return currentDifficulty;
    }

    public String getCurrentObjectiveText() {
        if (!map1GateUnlocked) {
            return "Lapor ke Komandan Vance di Zona Aman";
        }
        if (!wardenDefeated) {
            return "Tembus Sektor 2 & Kalahkan WARDEN-02";
        }
        if (!valkyrieDefeated) {
            return "Tembus Sektor 3 & Kalahkan VALKYRIE-07";
        }
        if (!finalBossDefeated) {
            return "Kalahkan Komandan Vex di Sektor 4";
        }
        return "Aktifkan Control Console di Sektor 4";
    }

    private void buildAllFourMaps() {
        maps.clear();
        allCheckpoints.clear();
        maps.put(1, buildMap1LandingZone());
        maps.put(2, buildMap2TransitDistrict());
        maps.put(3, buildMap3TowerCorridor());
        maps.put(4, buildMap4CentralControlRoom());
    }

    private Platform styledPlatform(double x, double y, double w, double h,
                                    Platform.Style style, Color body, Color trim, Color border) {
        Platform p = new Platform(x, y, w, h).setStyle(style);
        p.setColors(body, trim, border);
        return p;
    }

    // =========================================================================
    // SEKTOR 1: ZONA PENDARATAN (Outdoor Sky-Helipad)
    // =========================================================================
    private GameMap buildMap1LandingZone() {
        GameMap m = new GameMap(
            1,
            "SECTOR 01  //  ALTITUDE 5,800M",
            "SEKTOR 1: ZONA PENDARATAN",
            "Dek Pendaratan Terbuka — Badai Langit Stratos-01",
            GameMap.Theme.LANDING_ZONE,
            2400, 720,
            new Color(12, 26, 52), new Color(28, 58, 86), new Color(45, 212, 191)
        );
        m.setDefaultSpawn(110, 524);
        m.configureRightPortal(2, 2280, 500, 434);

        Color body = new Color(34, 49, 74);
        Color trim = new Color(45, 212, 191);
        Color border = new Color(72, 98, 134);

        m.addPlatform(styledPlatform(0, 580, 680, 140, Platform.Style.HELIPAD, body, trim, border));
        m.addPlatform(styledPlatform(680, 580, 440, 140, Platform.Style.HELIPAD, body, trim, border));
        m.addPlatform(styledPlatform(830, 490, 180, 20, Platform.Style.HELIPAD, body, trim, border).setOneWay(true));
        m.addPlatform(styledPlatform(1240, 560, 520, 160, Platform.Style.HELIPAD, body, trim, border));
        m.addPlatform(styledPlatform(1410, 468, 200, 20, Platform.Style.HELIPAD, body, trim, border).setOneWay(true));
        m.addPlatform(styledPlatform(1880, 560, 520, 160, Platform.Style.HELIPAD, body, trim, border));

        Platform bulkhead = styledPlatform(640, 0, 36, 410, Platform.Style.HELIPAD,
            new Color(22, 34, 56), new Color(71, 85, 105), new Color(56, 78, 112));
        m.addPlatform(bulkhead);

        map1Gate = new SecurityGate(640, 410, 36, 170, SecurityGate.GateMode.COMMANDER_LOCKED);
        m.addGate(map1Gate);

        Checkpoint cp1 = new Checkpoint(1, "Uplink Node #1", 180, 580);
        allCheckpoints.add(cp1);
        m.addInteractable(cp1);
        checkpointSpawnX = cp1.getSpawnX();
        checkpointSpawnY = cp1.getSpawnY();

        m.addInteractable(new TechMerchantNPC("Riku [Armory Tech]", 330, 580));
        m.addInteractable(new CommanderNPC(470, 580));

        m.addEnemy(new PatrolAndroid(890, 526, 720, 1080));
        m.addEnemy(new PatrolAndroid(1460, 506, 1265, 1730));
        m.addEnemy(new Drone(1560, 425, 1320, 1720));
        m.addEnemy(new Turret(2140, 520));
        return m;
    }

    // =========================================================================
    // SEKTOR 2: DISTRIK TRANSISI (Neon Industrial Sky-Rail)
    // =========================================================================
    private GameMap buildMap2TransitDistrict() {
        GameMap m = new GameMap(
            2,
            "SECTOR 02  //  MIDTOWN TRANSIT DECK",
            "SEKTOR 2: DISTRIK TRANSISI",
            "Jalur Monorail Industri — Jebakan Laser & WARDEN-02",
            GameMap.Theme.TRANSIT_DISTRICT,
            3200, 720,
            new Color(10, 12, 34), new Color(24, 24, 62), new Color(56, 189, 248)
        );
        m.configureLeftPortal(1, 70, 500, 434);
        m.configureRightPortal(3, 3060, 420, 354);

        Color body = new Color(30, 36, 56);
        Color trim = new Color(56, 189, 248);
        Color border = new Color(74, 86, 118);

        m.addPlatform(styledPlatform(0, 560, 560, 160, Platform.Style.INDUSTRIAL, body, trim, border));
        m.addPlatform(new MovingPlatform(620, 540, 170, 24, 910, 540, 130));
        m.addPlatform(styledPlatform(1120, 540, 620, 180, Platform.Style.INDUSTRIAL, body, trim, border));
        m.addPlatform(styledPlatform(1360, 448, 260, 18, Platform.Style.INDUSTRIAL, body, new Color(250, 204, 21), border).setOneWay(true));
        m.addHazard(new LaserTrap(1275, 420, 10, 120, 24, 2.0, 1.35, 0.0));
        m.addHazard(new LaserTrap(1650, 420, 10, 120, 24, 2.0, 1.35, 1.4));

        m.addPlatform(styledPlatform(1860, 520, 190, 200, Platform.Style.INDUSTRIAL, body, trim, border));
        m.addHazard(new LaserTrap(1950, 405, 10, 115, 24, 1.9, 1.30, 0.7));
        m.addPlatform(new MovingPlatform(2100, 520, 160, 24, 2100, 440, 85));

        Platform bossArena = styledPlatform(2320, 480, 880, 240, Platform.Style.INDUSTRIAL,
            new Color(34, 34, 58), new Color(239, 68, 68), new Color(82, 70, 108));
        m.addPlatform(bossArena);

        wardenEntryBarrier = new EnergyBarrier(2320, 0, 24, 480, false, new Color(239, 68, 68));
        wardenExitBarrier = new EnergyBarrier(3140, 0, 24, 480, true, new Color(239, 68, 68));
        m.addPlatform(wardenEntryBarrier);
        m.addPlatform(wardenExitBarrier);

        wardenBoss = new WardenBoss(2920, 480, 2348, 3136, 2430);
        m.addEnemy(wardenBoss);

        Checkpoint cp2 = new Checkpoint(2, "Uplink Node #2", 210, 560);
        allCheckpoints.add(cp2);
        m.addInteractable(cp2);
        m.addInteractable(new TechMerchantNPC("Kael [Tech-Merchant]", 390, 560));

        m.addEnemy(new PatrolAndroid(1420, 486, 1305, 1625));
        m.addEnemy(new Drone(1480, 365, 1180, 1700));
        m.addEnemy(new Turret(1690, 500));
        return m;
    }

    // =========================================================================
    // SEKTOR 3: KORIDOR MENARA KENDALI (Interior High-Security Spire)
    // =========================================================================
    private GameMap buildMap3TowerCorridor() {
        GameMap m = new GameMap(
            3,
            "SECTOR 03  //  CENTRAL SPIRE INTERIOR",
            "SEKTOR 3: KORIDOR MENARA KENDALI",
            "Menara Server Keamanan Tinggi — Jalur Pintas & VALKYRIE-07",
            GameMap.Theme.TOWER_CORRIDOR,
            3400, 720,
            new Color(15, 11, 28), new Color(28, 16, 44), new Color(192, 132, 252)
        );
        m.configureLeftPortal(2, 70, 520, 454);
        m.configureRightPortal(4, 3260, 480, 414);

        Color body = new Color(30, 22, 48);
        Color trim = new Color(192, 132, 252);
        Color border = new Color(78, 56, 116);

        m.addPlatform(styledPlatform(0, 580, 2240, 140, Platform.Style.TOWER_METAL, body, trim, border));
        m.addPlatform(styledPlatform(460, 490, 140, 18, Platform.Style.TOWER_METAL, body, trim, border).setOneWay(true));
        m.addPlatform(styledPlatform(640, 405, 200, 18, Platform.Style.TOWER_METAL, body, trim, border).setOneWay(true));
        m.addPlatform(styledPlatform(900, 360, 460, 24, Platform.Style.TOWER_METAL, body, trim, border));
        m.addHazard(new LaserTrap(1080, 240, 10, 120, 26, 1.75, 1.35, 0.2));
        m.addHazard(new LaserTrap(1260, 240, 10, 120, 26, 1.75, 1.35, 1.5));

        m.addPlatform(new MovingPlatform(1410, 360, 150, 24, 1610, 360, 145));
        m.addPlatform(styledPlatform(1800, 380, 320, 24, Platform.Style.TOWER_METAL, body, trim, border));
        m.addHazard(new LaserTrap(1560, 460, 10, 120, 26, 1.85, 1.30, 0.9));

        Platform bossArena = styledPlatform(2350, 540, 1050, 180, Platform.Style.TOWER_METAL,
            new Color(34, 22, 54), new Color(216, 180, 254), new Color(92, 60, 128));
        m.addPlatform(bossArena);

        Platform ledgeL = styledPlatform(2610, 448, 150, 16, Platform.Style.TOWER_METAL,
            new Color(44, 30, 68), new Color(216, 180, 254), new Color(98, 68, 132)).setOneWay(true);
        m.addPlatform(ledgeL);

        Platform ledgeR = styledPlatform(2980, 448, 150, 16, Platform.Style.TOWER_METAL,
            new Color(44, 30, 68), new Color(216, 180, 254), new Color(98, 68, 132)).setOneWay(true);
        m.addPlatform(ledgeR);

        valkyrieEntryBarrier = new EnergyBarrier(2350, 0, 24, 540, false, new Color(192, 132, 252));
        valkyrieExitBarrier = new EnergyBarrier(3340, 0, 24, 540, true, new Color(192, 132, 252));
        m.addPlatform(valkyrieEntryBarrier);
        m.addPlatform(valkyrieExitBarrier);

        valkyrieBoss = new ValkyrieBoss(3040, 540, 2378, 3336, 2460);
        m.addEnemy(valkyrieBoss);

        Checkpoint cp3 = new Checkpoint(3, "Uplink Node #3", 210, 580);
        allCheckpoints.add(cp3);
        m.addInteractable(cp3);
        m.addInteractable(new TechMerchantNPC("Vira [Spire Tech]", 345, 580));

        map3ShortcutGate = new SecurityGate(1920, 404, 32, 176, SecurityGate.GateMode.ONE_WAY_EAST_SHORTCUT);
        m.addGate(map3ShortcutGate);

        m.addInteractable(new TechMerchantNPC("Sera [Field Engineer]", 2055, 580));

        m.addEnemy(new PatrolAndroid(1000, 526, 880, 1240));
        m.addEnemy(new Turret(1380, 540));
        m.addEnemy(new PatrolAndroid(1740, 526, 1600, 1890));

        m.addEnemy(new PatrolAndroid(1120, 306, 920, 1320));
        m.addEnemy(new Drone(1520, 275, 1360, 1820));
        m.addEnemy(new Turret(2040, 340));
        return m;
    }

    // =========================================================================
    // SEKTOR 4: RUANG KENDALI UTAMA (The Red Core Sanctum)
    // =========================================================================
    private GameMap buildMap4CentralControlRoom() {
        GameMap m = new GameMap(
            4,
            "SECTOR 04  //  APEX REACTOR SANCTUM",
            "SEKTOR 4: RUANG KENDALI UTAMA",
            "Kubah Inti Energi Stratos-01 — Komandan Vex Menunggu",
            GameMap.Theme.CONTROL_SANCTUM,
            1600, 720,
            new Color(22, 6, 14), new Color(52, 12, 24), new Color(239, 68, 68)
        );
        m.configureLeftPortal(3, 70, 524, 454);

        Platform mainDeck = styledPlatform(0, 580, 1600, 140, Platform.Style.CITADEL,
            new Color(36, 20, 32), new Color(239, 68, 68), new Color(98, 48, 68));
        m.addPlatform(mainDeck);

        Platform leftLedge = styledPlatform(570, 456, 155, 16, Platform.Style.CITADEL,
            new Color(48, 26, 40), new Color(250, 204, 21), new Color(118, 56, 78)).setOneWay(true);
        m.addPlatform(leftLedge);

        Platform rightLedge = styledPlatform(1090, 456, 155, 16, Platform.Style.CITADEL,
            new Color(48, 26, 40), new Color(250, 204, 21), new Color(118, 56, 78)).setOneWay(true);
        m.addPlatform(rightLedge);

        Checkpoint cp4 = new Checkpoint(4, "Uplink Node #4", 115, 580);
        allCheckpoints.add(cp4);
        m.addInteractable(cp4);
        m.addInteractable(new TechMerchantNPC("Orin [Sanctum Tech]", 248, 580));

        map4FogGate = new FogGate(392, 0, 28, 580);
        m.addPlatform(map4FogGate);
        m.addInteractable(map4FogGate);

        vexConsoleBarrier = new EnergyBarrier(1396, 0, 24, 580, true, new Color(239, 68, 68));
        m.addPlatform(vexConsoleBarrier);

        finalBossVex = new FinalBossVex(1200, 580, 426, 1390);
        m.addEnemy(finalBossVex);

        controlConsole = new ControlConsole(1468, 580);
        m.addInteractable(controlConsole);

        return m;
    }

    // =========================================================================
    // STAGE TRANSITION STATE MACHINE
    // =========================================================================

    private void beginStageTransition(int targetMapId, double spawnX, double spawnY) {
        GameMap target = maps.get(targetMapId);
        if (target == null) {
            return;
        }
        this.pendingMapId = targetMapId;
        this.pendingSpawnX = spawnX;
        this.pendingSpawnY = spawnY;
        this.transitionCode = target.getSectorCode();
        this.transitionName = target.getSectorName();
        this.transitionSubtitle = target.getSectorSubtitle();
        this.transitionAccent = target.getSkylineAccent();

        this.transitionPhase = TransitionPhase.FADE_OUT;
        this.transitionTimer = TRANSITION_FADE_OUT;
        SoundManager.getInstance().play(Sfx.SECTOR_TRANSITION, 0.85f);
    }

    private void startIntroTitleCard(GameMap map) {
        if (map == null) return;
        this.transitionCode = map.getSectorCode();
        this.transitionName = map.getSectorName();
        this.transitionSubtitle = map.getSectorSubtitle();
        this.transitionAccent = map.getSkylineAccent();
        this.transitionPhase = TransitionPhase.HOLD;
        this.transitionTimer = 0.70;
        SoundManager.getInstance().play(Sfx.SECTOR_TRANSITION, 0.75f);
    }

    private boolean updateStageTransition(double dt) {
        if (transitionPhase == TransitionPhase.NONE) {
            return false;
        }

        transitionTimer -= dt;
        if (transitionPhase == TransitionPhase.FADE_OUT) {
            if (transitionTimer <= 0.0) {
                loadMap(pendingMapId, pendingSpawnX, pendingSpawnY, false);
                transitionPhase = TransitionPhase.HOLD;
                transitionTimer = TRANSITION_HOLD;
            }
            return true; // Bekukan gameplay selama shutter menutup
        }

        if (transitionPhase == TransitionPhase.HOLD) {
            if (transitionTimer <= 0.0) {
                transitionPhase = TransitionPhase.FADE_IN;
                transitionTimer = TRANSITION_FADE_IN;
            }
            return true; // Bekukan gameplay selama Title Card tampil
        }

        if (transitionPhase == TransitionPhase.FADE_IN) {
            if (transitionTimer <= 0.0) {
                transitionPhase = TransitionPhase.NONE;
                transitionTimer = 0.0;
            }
            return false; // Gameplay langsung hidup kembali saat tirai terbuka
        }
        return false;
    }

    public boolean isTransitioning() {
        return transitionPhase == TransitionPhase.FADE_OUT || transitionPhase == TransitionPhase.HOLD;
    }

    public void update(double dt, InputHandler input) {
        if (portalCooldown > 0.0) {
            portalCooldown = Math.max(0.0, portalCooldown - dt);
        }
        if (notificationTimer > 0.0) {
            notificationTimer = Math.max(0.0, notificationTimer - dt);
        }

        // Jalankan transisi antar stage terlebih dahulu
        if (updateStageTransition(dt)) {
            return;
        }

        updateFloatingTexts(dt);

        if (hitstopTimer > 0.0) {
            hitstopTimer = Math.max(0.0, hitstopTimer - dt);
            return;
        }

        currentMap.update(dt);
        if (activeDroppedPoint != null && activeDroppedPoint.getMapId() == currentMap.getMapId()) {
            activeDroppedPoint.updateInteractable(dt);
        }

        if (player == null) {
            return;
        }

        player.update(dt, input, currentMap.getPlatforms(), currentMap.getWidth(), currentMap.getPitKillY());

        checkBossTriggers();
        updateInteractionCheck(input);

        List<Projectile> playerSpawns = player.drainPendingProjectiles();
        if (!playerSpawns.isEmpty()) {
            projectiles.addAll(playerSpawns);
        }
        double[] shakeReq = player.consumePendingCameraShake();
        if (shakeReq != null) {
            camera.triggerShake(shakeReq[0], shakeReq[1]);
        }

        for (Enemy enemy : currentMap.getEnemies()) {
            if (enemy.isAlive()) {
                enemy.updateAI(dt, player, currentMap.getPlatforms(), currentMap.getWidth(), currentMap.getPitKillY());
                List<Projectile> enemyShots = enemy.drainPendingProjectiles();
                if (!enemyShots.isEmpty()) {
                    projectiles.addAll(enemyShots);
                }
                if (enemy instanceof Boss) {
                    double[] bossShake = ((Boss) enemy).consumePendingCameraShake();
                    if (bossShake != null) {
                        camera.triggerShake(bossShake[0], bossShake[1]);
                    }
                }
            }
        }

        resolveMeleeCombat();
        updateProjectiles(dt);
        checkEnemyDefeats();
        checkHazardCollisions();

        if (!player.isAlive()) {
            handlePlayerDeath();
            return;
        }

        checkPortalTransitions();
        camera.follow(player, dt);
    }

    private void checkBossTriggers() {
        if (inBossFight || !player.isAlive()) {
            return;
        }
        for (Enemy enemy : currentMap.getEnemies()) {
            if (enemy instanceof Boss) {
                Boss boss = (Boss) enemy;
                if (boss == finalBossVex) {
                    continue;
                }
                if (!boss.isPermanentlyDefeated() && boss.isAlive() && !boss.isEngaged()
                        && player.getX() >= boss.getTriggerX()) {
                    boss.engage();
                    activeBoss = boss;
                    inBossFight = true;

                    if (boss == wardenBoss && wardenEntryBarrier != null) {
                        wardenEntryBarrier.lock();
                    } else if (boss == valkyrieBoss && valkyrieEntryBarrier != null) {
                        valkyrieEntryBarrier.lock();
                    }

                    camera.triggerShake(6.5, 0.25);
                    showNotification("PERINGATAN ANCAMAN TINGGI: " + boss.getBossTitle());
                    break;
                }
            }
        }
    }

    private void updateInteractionCheck(InputHandler input) {
        nearestInteractable = null;
        if (!player.isAlive()) {
            return;
        }

        Rectangle2D.Double playerBounds = player.getBounds();
        double bestDist = Double.MAX_VALUE;

        if (activeDroppedPoint != null && activeDroppedPoint.getMapId() == currentMap.getMapId()
                && activeDroppedPoint.canInteract(player)
                && playerBounds.intersects(activeDroppedPoint.getInteractionBounds())) {
            nearestInteractable = activeDroppedPoint;
            bestDist = 0.0;
        }

        for (Interactable item : currentMap.getInteractables()) {
            if (!item.canInteract(player)) {
                continue;
            }
            Rectangle2D.Double ib = item.getInteractionBounds();
            if (playerBounds.intersects(ib)) {
                double dist = Math.abs(player.getCenterX() - ib.getCenterX());
                if (dist < bestDist) {
                    bestDist = dist;
                    nearestInteractable = item;
                }
            }
        }

        if (nearestInteractable != null && input.isActionJustPressed(GameAction.INTERACT)) {
            nearestInteractable.interact(player, this);
        }
    }

    private void resolveMeleeCombat() {
        Rectangle2D.Double playerHitbox = player.getActiveMeleeHitbox();
        if (playerHitbox != null && player.isAlive()) {
            int attackId = player.getCurrentAttackId();
            double kbMag = player.getActiveMeleeKnockback();
            int engGain = player.getActiveMeleeEnergyGain();
            boolean isSkillHit = player.isActiveMeleeSkill();

            for (Enemy enemy : currentMap.getEnemies()) {
                if (!enemy.isAlive()) continue;
                if (enemy instanceof Boss && !((Boss) enemy).isEngaged()) continue;
                if (enemy instanceof FinalBossVex && ((FinalBossVex) enemy).isPhaseTransitioning()) continue;

                if (playerHitbox.intersects(enemy.getBounds()) && enemy.tryMarkPlayerAttackHit(attackId)) {
                    boolean[] critFlag = new boolean[1];
                    int dmg = player.computeMeleeDamageForTarget(enemy, critFlag);
                    boolean counterBoost = player.consumeCounterBuff();
                    if (counterBoost) {
                        dmg = (int) Math.round(dmg * 1.30);
                    }
                    double kbX = player.isFacingRight() ? kbMag : -kbMag;

                    enemy.setLastHitWasSkill(isSkillHit);
                    enemy.takeDamage(dmg, kbX);
                    if (engGain > 0) {
                        player.addEnergy(engGain);
                    }

                    if (critFlag[0] || counterBoost) {
                        hitstopTimer = Math.max(hitstopTimer, 0.045);
                    }
                    camera.triggerShake((critFlag[0] || counterBoost) ? 5.5 : (isSkillHit ? 4.5 : 3.0),
                        (critFlag[0] || counterBoost) ? 0.12 : 0.09);
                    SoundManager.getInstance().play(Sfx.HIT_ENEMY, (critFlag[0] || counterBoost) ? 1.0f : 0.85f);

                    String dmgLabel = counterBoost ? ("COUNTER -" + dmg)
                                    : (critFlag[0] ? ("CRIT -" + dmg) : ("-" + dmg));
                    Color dmgColor = counterBoost ? new Color(250, 204, 21)
                                   : (critFlag[0] ? new Color(244, 114, 182) : new Color(248, 250, 252));
                    spawnFloatingText(enemy.getCenterX() - ((critFlag[0] || counterBoost) ? 30 : 10),
                        enemy.getY() - 10, dmgLabel, dmgColor, (critFlag[0] || counterBoost) ? 0.95 : 0.70);
                }
            }
        }

        if (player.isAlive()) {
            Rectangle2D.Double playerBounds = player.getBounds();
            for (Enemy enemy : currentMap.getEnemies()) {
                if (!enemy.isAlive()) continue;
                Rectangle2D.Double enemyHitbox = enemy.getActiveAttackHitbox();
                if (enemyHitbox != null && enemyHitbox.intersects(playerBounds)) {
                    if (player.isCombatEvading()) {
                        if (enemy.tryConsumeAttackHitOnPlayer() && player.triggerPerfectDodge()) {
                            hitstopTimer = Math.max(hitstopTimer, 0.065);
                            spawnFloatingText(player.getCenterX() - 48, player.getY() - 18,
                                "PERFECT DODGE! +COUNTER", new Color(45, 212, 191), 1.05);
                        }
                    } else if (!player.isInvincible() && enemy.tryConsumeAttackHitOnPlayer()) {
                        int hpBefore = player.getHp();
                        player.takeDamage(enemy.getActiveAttackDamage(), enemy.getActiveAttackKnockback());
                        int actualDmg = hpBefore - player.getHp();
                        camera.triggerShake(5.5, 0.14);
                        spawnFloatingText(player.getCenterX() - 10, player.getY() - 10, "-" + actualDmg, new Color(248, 113, 113), 0.75);
                    }
                }
            }
        }
    }

    private void updateProjectiles(double dt) {
        Iterator<Projectile> it = projectiles.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            p.update(dt);
            p.checkWorldCollision(currentMap.getPlatforms(), currentMap.getWidth());

            if (p.isActive() && p.isFromPlayer()) {
                Rectangle2D.Double pb = p.getBounds();
                for (Enemy enemy : currentMap.getEnemies()) {
                    if (!enemy.isAlive() || p.hasHit(enemy)) continue;
                    if (enemy instanceof Boss && !((Boss) enemy).isEngaged()) continue;
                    if (enemy instanceof FinalBossVex && ((FinalBossVex) enemy).isPhaseTransitioning()) continue;

                    if (pb.intersects(enemy.getBounds())) {
                        boolean counterBoost = player.consumeCounterBuff();
                        int finalDmg = counterBoost ? (int) Math.round(p.getDamage() * 1.30) : p.getDamage();
                        enemy.setLastHitWasSkill(p.getType() == Projectile.Type.CHARGED_BEAM);
                        enemy.takeDamage(finalDmg, p.getKnockbackX());
                        p.markHit(enemy);
                        if (p.getEnergyGainOnHit() > 0) {
                            player.addEnergy(p.getEnergyGainOnHit());
                        }
                        if (counterBoost) {
                            hitstopTimer = Math.max(hitstopTimer, 0.040);
                        }
                        camera.triggerShake(p.getType() == Projectile.Type.CHARGED_BEAM ? 5.0 : 2.5, 0.08);
                        SoundManager.getInstance().play(Sfx.HIT_ENEMY, counterBoost ? 0.98f : 0.78f);
                        String txt = counterBoost ? ("COUNTER -" + finalDmg) : ("-" + finalDmg);
                        Color col = counterBoost ? new Color(250, 204, 21) : new Color(125, 211, 252);
                        spawnFloatingText(enemy.getCenterX() - (counterBoost ? 30 : 10), enemy.getY() - 8, txt, col, counterBoost ? 0.95 : 0.70);
                        if (!p.isActive()) break;
                    }
                }
            } else if (p.isActive() && !p.isFromPlayer() && player.isAlive()
                    && !p.hasHit(player) && p.getBounds().intersects(player.getBounds())) {
                if (player.isCombatEvading()) {
                    p.markHit(player);
                    if (player.triggerPerfectDodge()) {
                        hitstopTimer = Math.max(hitstopTimer, 0.065);
                        spawnFloatingText(player.getCenterX() - 48, player.getY() - 18,
                            "PERFECT DODGE! +COUNTER", new Color(45, 212, 191), 1.05);
                    }
                } else if (!player.isInvincible()) {
                    int hpBefore = player.getHp();
                    player.takeDamage(p.getDamage(), p.getKnockbackX());
                    p.markHit(player);
                    int actualDmg = hpBefore - player.getHp();
                    camera.triggerShake(4.8, 0.12);
                    spawnFloatingText(player.getCenterX() - 10, player.getY() - 10, "-" + actualDmg, new Color(248, 113, 113), 0.75);
                }
            }

            if (!p.isActive()) {
                it.remove();
            }
        }
    }

    private void checkEnemyDefeats() {
        for (Enemy enemy : currentMap.getEnemies()) {
            if (enemy.claimRewardIfDead()) {
                int sp = enemy.getSkillPointReward();
                player.addSkillPoints(sp);
                spawnFloatingText(enemy.getCenterX() - 22, enemy.getY() - 24, "+" + sp + " SP", new Color(250, 204, 21), 1.25);

                if (enemy.wasLastHitBySkill() && player.onSkillKillReward()) {
                    SoundManager.getInstance().play(Sfx.PICKUP_SP, 0.85f);
                    spawnFloatingText(player.getCenterX() - 44, player.getY() - 24, "EXECUTE RESET! +20 ENG", new Color(244, 114, 182), 1.15);
                }
                if (enemy instanceof Boss) {
                    SoundManager.getInstance().play(Sfx.BOSS_DEFEAT);
                    handleBossDefeated((Boss) enemy);
                } else {
                    SoundManager.getInstance().play(Sfx.ENEMY_DEATH, 0.82f);
                }
            }
        }
    }

    private void handleBossDefeated(Boss boss) {
        boss.markPermanentlyDefeated();
        inBossFight = false;
        activeBoss = null;
        projectiles.clear();
        camera.triggerShake(10.0, 0.42);

        if (boss == wardenBoss) {
            wardenDefeated = true;
            if (wardenEntryBarrier != null) wardenEntryBarrier.unlock();
            if (wardenExitBarrier != null) wardenExitBarrier.unlock();
            showNotification("MINI-BOSS DIKALAHKAN: WARDEN-02 — BARRIER SEKTOR 3 TERBUKA! (+180 SP)");
        } else if (boss == valkyrieBoss) {
            valkyrieDefeated = true;
            if (valkyrieEntryBarrier != null) valkyrieEntryBarrier.unlock();
            if (valkyrieExitBarrier != null) valkyrieExitBarrier.unlock();
            showNotification("MINI-BOSS DIKALAHKAN: VALKYRIE-07 — BARRIER RUANG KENDALI TERBUKA! (+240 SP)");
        } else if (boss == finalBossVex) {
            finalBossDefeated = true;
            if (map4FogGate != null) map4FogGate.dissolve();
            if (vexConsoleBarrier != null) vexConsoleBarrier.unlock();
            if (controlConsole != null) controlConsole.setUnlocked(true);
            showNotification("KOMANDAN VEX TUMBANG (+500 SP)! AKTIFKAN CONTROL CONSOLE DI UJUNG TIMUR!");
        }
    }

    private void checkHazardCollisions() {
        if (!player.isAlive()) {
            return;
        }
        Rectangle2D.Double playerBounds = player.getBounds();
        for (Hazard hazard : currentMap.getHazards()) {
            if (!hazard.isActive()) continue;
            if (playerBounds.intersects(hazard.getBounds())) {
                if (hazard instanceof LaserTrap) {
                    LaserTrap trap = (LaserTrap) hazard;
                    if (!player.isRespawnProtected() && trap.tryConsumeDamageTick()) {
                        int actualDmg = player.takeHazardDamage(trap.getHazardDamage(), trap.getKnockbackX(player));
                        if (actualDmg > 0) {
                            camera.triggerShake(5.5, 0.15);
                            spawnFloatingText(player.getCenterX() - 16, player.getY() - 12, "LASER -" + actualDmg, new Color(239, 68, 68), 0.80);
                        }
                    }
                } else if (!player.isRespawnProtected()) {
                    player.takeHazardDamage(hazard.getHazardDamage(), hazard.getKnockbackX(player));
                    camera.triggerShake(5.0, 0.14);
                }
            }
        }
    }

    private void checkPortalTransitions() {
        if (portalCooldown > 0.0 || inBossFight || transitionPhase != TransitionPhase.NONE) {
            return;
        }

        if (currentMap.getRightTargetMapId() > 0 && player.getRight() >= currentMap.getWidth() - 16.0) {
            int nextId = currentMap.getRightTargetMapId();
            GameMap target = maps.get(nextId);
            if (target != null) {
                beginStageTransition(nextId, target.getLeftSpawnX(), target.getLeftSpawnY());
                return;
            }
        }

        if (currentMap.getLeftTargetMapId() > 0 && player.getX() <= 16.0) {
            int prevId = currentMap.getLeftTargetMapId();
            GameMap target = maps.get(prevId);
            if (target != null) {
                beginStageTransition(prevId, target.getRightSpawnX(), target.getRightSpawnY());
            }
        }
    }

    private void resetAllStandardEnemiesAndUnfinishedBosses() {
        for (GameMap map : maps.values()) {
            map.resetEnemies();
        }
        if (wardenEntryBarrier != null) wardenEntryBarrier.unlock();
        if (wardenExitBarrier != null) {
            if (wardenDefeated) wardenExitBarrier.unlock(); else wardenExitBarrier.lock();
        }
        if (valkyrieEntryBarrier != null) valkyrieEntryBarrier.unlock();
        if (valkyrieExitBarrier != null) {
            if (valkyrieDefeated) valkyrieExitBarrier.unlock(); else valkyrieExitBarrier.lock();
        }
        if (map4FogGate != null) {
            if (finalBossDefeated) map4FogGate.dissolve(); else map4FogGate.resetGate();
        }
        if (vexConsoleBarrier != null) {
            if (finalBossDefeated) vexConsoleBarrier.unlock(); else vexConsoleBarrier.lock();
        }
        if (controlConsole != null) {
            controlConsole.setUnlocked(finalBossDefeated);
        }
        activeBoss = null;
        inBossFight = false;
    }

    private double findSafeFloorY(GameMap map, double centerX, double fallbackFootY) {
        double bestY = Double.MAX_VALUE;
        for (Platform p : map.getPlatforms()) {
            if (!p.isSolid() || p instanceof MovingPlatform
                    || p instanceof SecurityGate || p instanceof EnergyBarrier || p instanceof FogGate) {
                continue;
            }
            if (centerX >= p.getX() + 6 && centerX <= p.getX() + p.getWidth() - 6 && p.getY() >= fallbackFootY - 30) {
                if (p.getY() < bestY) {
                    bestY = p.getY();
                }
            }
        }
        return (bestY < Double.MAX_VALUE) ? bestY : fallbackFootY;
    }

    private void handlePlayerDeath() {
        int deathMapId = currentMap.getMapId();
        boolean fellInPit = player.didFallIntoPit();
        double rawDropX = fellInPit ? player.getLastSafeX() : player.getX();
        double rawDropY = fellInPit ? player.getLastSafeY() : player.getY();
        double floorY = findSafeFloorY(currentMap, rawDropX + 18.0, rawDropY + player.getHeight());

        int droppedSp = player.dropAllSkillPoints();

        lastDeathCause = fellInPit
            ? "Unit terjatuh ke jurang langit Stratos-01 (" + currentMap.getSectorName() + ")"
            : "Chassis android hancur dalam pertempuran (" + currentMap.getSectorName() + ")";

        if (droppedSp > 0) {
            boolean overwroteOld = (activeDroppedPoint != null);
            activeDroppedPoint = new DroppedPoint(deathMapId, rawDropX + 4.0, floorY - 34.0, droppedSp);
            lastDeathSpStatus = overwroteOld
                ? droppedSp + " SP terjatuh di Sektor " + deathMapId + "  (Data Core sebelumnya hangus!)"
                : droppedSp + " SP terjatuh di Sektor " + deathMapId + "  (Ambil kembali sebelum gugur lagi)";
        } else if (activeDroppedPoint != null) {
            int lost = activeDroppedPoint.getAmount();
            activeDroppedPoint = null;
            lastDeathSpStatus = "Data Core sebelumnya (" + lost + " SP) hangus permanen!";
        } else {
            lastDeathSpStatus = "Tidak ada Skill Points yang terjatuh.";
        }

        nearestInteractable = null;
        camera.triggerShake(8.0, 0.30);
        SoundManager.getInstance().play(Sfx.PLAYER_DEATH);
        deathScreenRequested = true;
    }

    public void confirmRespawn() {
        projectiles.clear();
        floatingTexts.clear();
        nearestInteractable = null;
        resetAllStandardEnemiesAndUnfinishedBosses();

        loadMap(checkpointMapId, checkpointSpawnX, checkpointSpawnY, false);
        player.respawnAt(checkpointSpawnX, checkpointSpawnY);
        camera.snapTo(player);
        SoundManager.getInstance().play(Sfx.CHECKPOINT, 0.85f);
        showNotification("REBOOT SELESAI — RESPAWN DI UPLINK NODE SEKTOR " + checkpointMapId);
    }

    public void loadMap(int mapId, double spawnX, double spawnY, boolean showBanner) {
        GameMap target = maps.get(mapId);
        if (target == null) {
            return;
        }
        this.currentMap = target;
        this.projectiles.clear();
        this.floatingTexts.clear();
        this.nearestInteractable = null;
        this.camera.setMapBounds(currentMap.getWidth(), currentMap.getHeight());

        if (player != null) {
            player.setX(spawnX);
            player.setY(spawnY);
            player.setVx(0.0);
            player.setVy(0.0);
            camera.snapTo(player);
        }

        for (Hazard h : currentMap.getHazards()) {
            if (h instanceof LaserTrap) {
                ((LaserTrap) h).resetTickCooldown();
            }
        }

        this.portalCooldown = 0.55;
        if (showBanner) {
            showNotification("MEMASUKI " + currentMap.getSectorName());
        }
    }

    private void syncActiveCheckpointVisuals() {
        for (Checkpoint cp : allCheckpoints) {
            boolean isCurrent = (cp.getMapId() == checkpointMapId
                && Math.abs(cp.getSpawnX() - checkpointSpawnX) < 5.0);
            cp.setActiveNode(isCurrent);
        }
    }

    private void spawnFloatingText(double x, double y, String text, Color color, double life) {
        floatingTexts.add(new FloatingText(x, y, text, color, life));
    }

    private void updateFloatingTexts(double dt) {
        Iterator<FloatingText> it = floatingTexts.iterator();
        while (it.hasNext()) {
            FloatingText ft = it.next();
            ft.y -= 36.0 * dt;
            ft.life -= dt;
            if (ft.life <= 0.0) {
                it.remove();
            }
        }
    }

    public void render(Graphics2D g2) {
        render(g2, "E");
    }

    public void render(Graphics2D g2, String interactKeyLabel) {
        currentMap.renderBackground(g2, camera);
        currentMap.renderWorld(g2, camera);

        if (activeDroppedPoint != null && activeDroppedPoint.getMapId() == currentMap.getMapId()) {
            activeDroppedPoint.renderInteractable(g2, camera);
        }

        if (player != null) {
            player.render(g2, camera);
        }

        for (Projectile p : projectiles) {
            p.render(g2, camera);
        }

        // Lapisan atmosfer & detail foreground unik tiap sektor
        currentMap.renderForeground(g2, camera);

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        for (FloatingText ft : floatingTexts) {
            int alpha = (int) Math.max(0, Math.min(255, 255 * (ft.life / ft.maxLife)));
            g2.setColor(new Color(ft.color.getRed(), ft.color.getGreen(), ft.color.getBlue(), alpha));
            g2.drawString(ft.text, camera.worldToScreenX(ft.x), camera.worldToScreenY(ft.y));
        }

        if (nearestInteractable != null && player != null && player.isAlive() && !isTransitioning()) {
            Rectangle2D.Double ib = nearestInteractable.getInteractionBounds();
            String label = "[" + interactKeyLabel + "] " + nearestInteractable.getPromptText();
            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            int pillW = g2.getFontMetrics().stringWidth(label) + 24;

            // Objek setinggi ruangan (seperti FogGate Sektor 4) menambatkan prompt di atas kepala pemain
            double anchorY = (ib.height > 180.0) ? Math.max(ib.y, player.getY() - 12.0) : ib.y;
            int px = camera.worldToScreenX(ib.getCenterX()) - pillW / 2;
            int py = camera.worldToScreenY(anchorY) - 34;

            px = Math.max(18, Math.min(camera.getViewportWidth() - pillW - 18, px));
            py = Math.max(196, py);

            g2.setColor(new Color(11, 18, 33, 236));
            g2.fillRect(px, py, pillW, 26);
            g2.setColor(currentMap.getSkylineAccent());
            g2.drawRect(px, py, pillW - 1, 25);
            g2.setColor(new Color(240, 253, 250));
            g2.drawString(label, px + 12, py + 17);
        }
    }

    /**
     * Render overlay transisi sinematik antar stage (Cyber-Shutter + Sector Title Card).
     */
    public void renderTransitionOverlay(Graphics2D g2, int screenW, int screenH) {
        if (transitionPhase == TransitionPhase.NONE) {
            return;
        }

        double closeRatio;
        double cardAlpha = 0.0;

        if (transitionPhase == TransitionPhase.FADE_OUT) {
            double t = 1.0 - (transitionTimer / TRANSITION_FADE_OUT);
            closeRatio = Math.max(0.0, Math.min(1.0, t * t * (3.0 - 2.0 * t)));
        } else if (transitionPhase == TransitionPhase.HOLD) {
            closeRatio = 1.0;
            double progress = 1.0 - (transitionTimer / TRANSITION_HOLD);
            cardAlpha = Math.min(1.0, progress / 0.22);
        } else {
            double t = transitionTimer / TRANSITION_FADE_IN;
            closeRatio = Math.max(0.0, Math.min(1.0, t * t * (3.0 - 2.0 * t)));
            cardAlpha = closeRatio;
        }

        // Tirai Cyber-Shutter atas & bawah menutup ke tengah layar
        int halfH = screenH / 2;
        int shutterH = (int) Math.round(halfH * closeRatio);
        g2.setColor(new Color(6, 10, 20));
        g2.fillRect(0, 0, screenW, shutterH);
        g2.fillRect(0, screenH - shutterH, screenW, shutterH + 2);

        // Garis tepi neon pada bilah shutter
        g2.setColor(new Color(transitionAccent.getRed(), transitionAccent.getGreen(), transitionAccent.getBlue(), 220));
        g2.fillRect(0, Math.max(0, shutterH - 3), screenW, 3);
        g2.fillRect(0, Math.min(screenH - 3, screenH - shutterH), screenW, 3);

        // Title Card Sektor saat layar tertutup penuh
        if (cardAlpha > 0.03) {
            int alpha = (int) Math.round(255 * Math.max(0.0, Math.min(1.0, cardAlpha)));

            // Grid halus di balik title card
            g2.setColor(new Color(transitionAccent.getRed(), transitionAccent.getGreen(), transitionAccent.getBlue(), alpha / 14));
            for (int gx = 0; gx < screenW; gx += 64) {
                g2.drawLine(gx, 0, gx, screenH);
            }

            // Garis pemisah horizontal
            int lineW = (int) (680 * cardAlpha);
            g2.setColor(new Color(transitionAccent.getRed(), transitionAccent.getGreen(), transitionAccent.getBlue(), alpha));
            g2.fillRect((screenW - lineW) / 2, 314, lineW, 3);

            // Kode Ketinggian / Sektor
            g2.setFont(new Font("Consolas", Font.BOLD, 16));
            g2.setColor(new Color(transitionAccent.getRed(), transitionAccent.getGreen(), transitionAccent.getBlue(), alpha));
            int codeW = transitionCode.length() * 10;
            g2.drawString(transitionCode, (screenW - codeW) / 2, 294);

            // Nama Besar Sektor
            g2.setFont(new Font("Consolas", Font.BOLD, 42));
            g2.setColor(new Color(241, 245, 249, alpha));
            int nameW = transitionName.length() * 23;
            g2.drawString(transitionName, Math.max(40, (screenW - nameW) / 2), 374);

            // Subjudul Atmosfer & Ancaman
            g2.setFont(new Font("Consolas", Font.PLAIN, 16));
            g2.setColor(new Color(148, 163, 184, alpha));
            int subW = transitionSubtitle.length() * 9;
            g2.drawString(transitionSubtitle, Math.max(40, (screenW - subW) / 2), 416);

            // Telemetry bar kecil di bawah
            int barW = 260;
            int bx = (screenW - barW) / 2;
            int by = 456;
            double loadFill = (transitionPhase == TransitionPhase.HOLD)
                ? (1.0 - (transitionTimer / TRANSITION_HOLD)) : 1.0;
            g2.setColor(new Color(30, 41, 59, alpha));
            g2.fillRect(bx, by, barW, 5);
            g2.setColor(new Color(transitionAccent.getRed(), transitionAccent.getGreen(), transitionAccent.getBlue(), alpha));
            g2.fillRect(bx, by, (int) Math.round(barW * Math.max(0.0, Math.min(1.0, loadFill))), 5);
        }
    }

    // --- Implementasi WorldContext ---

    @Override
    public void activateCheckpoint(int mapId, double spawnX, double spawnY) {
        this.checkpointMapId = mapId;
        this.checkpointSpawnX = spawnX;
        this.checkpointSpawnY = spawnY;
        syncActiveCheckpointVisuals();
        if (player != null) {
            player.refillAtCheckpoint();
            spawnFloatingText(player.getCenterX() - 48, player.getY() - 18, "FULL RESTORE", new Color(45, 212, 191), 1.2);
        }
        resetAllStandardEnemiesAndUnfinishedBosses();
        SoundManager.getInstance().play(Sfx.CHECKPOINT);
        showNotification("UPLINK NODE SEKTOR " + mapId + " DISINKRONKAN — HP, ENERGI & REPAIR KIT PENUH | MUSUH DIRESET");
    }

    @Override
    public void collectDroppedPoints() {
        if (activeDroppedPoint == null || player == null) {
            return;
        }
        int recovered = activeDroppedPoint.getAmount();
        double fx = activeDroppedPoint.getX();
        double fy = activeDroppedPoint.getY();
        activeDroppedPoint = null;
        player.addSkillPoints(recovered);
        SoundManager.getInstance().play(Sfx.PICKUP_SP);
        spawnFloatingText(fx - 20, fy - 16, "+" + recovered + " SP RECOVERED", new Color(250, 204, 21), 1.3);
        showNotification("DATA CORE DIPULIHKAN: +" + recovered + " SKILL POINTS!");
    }

    @Override
    public void openDialog(String speaker, String text) {
        this.pendingDialogSpeaker = speaker;
        this.pendingDialogText = text;
        this.dialogRequested = true;
    }

    @Override
    public void openShop() {
        this.shopRequested = true;
    }

    @Override
    public void unlockMap1Gate() {
        if (!map1GateUnlocked) {
            this.map1GateUnlocked = true;
            if (map1Gate != null) {
                map1Gate.unlock();
            }
            SoundManager.getInstance().play(Sfx.GATE_OPEN);
            showNotification("GERBANG SEKTOR 1 DIBUKA — OPERASI PENYUSUPAN DIMULAI!");
        }
    }

    @Override
    public void unlockMap3Shortcut() {
        if (!map3ShortcutUnlocked) {
            this.map3ShortcutUnlocked = true;
            if (map3ShortcutGate != null) {
                map3ShortcutGate.unlock();
            }
            SoundManager.getInstance().play(Sfx.GATE_OPEN);
            showNotification("SHORTCUT KORIDOR SEKTOR 3 TERBUKA PERMANEN!");
        }
    }

    @Override
    public void enterBossArena() {
        if (inBossFight || finalBossDefeated || finalBossVex == null || player == null) {
            return;
        }
        player.setX(450.0);
        player.setY(524.0);
        player.setVx(0.0);
        player.setVy(0.0);
        player.setFacingRight(true);

        if (map4FogGate != null) {
            map4FogGate.lockForBossFight();
        }
        if (vexConsoleBarrier != null) {
            vexConsoleBarrier.lock();
        }

        finalBossVex.engage();
        activeBoss = finalBossVex;
        inBossFight = true;

        camera.triggerShake(8.0, 0.30);
        SoundManager.getInstance().play(Sfx.GATE_OPEN);
        showNotification("PERTARUNGAN PUNCAK: " + finalBossVex.getBossTitle());
    }

    @Override
    public void triggerVictory() {
        this.victoryRequested = true;
        showNotification("INTI STRATOS-01 AMAN — OPERASI PROTOCOL: SKYLINE SELESAI!");
    }

    @Override
    public void showNotification(String message) {
        this.notificationText = message;
        this.notificationTimer = 3.2;
    }

    public boolean consumeDialogRequest() {
        if (dialogRequested) {
            dialogRequested = false;
            return true;
        }
        return false;
    }

    public boolean consumeShopRequest() {
        if (shopRequested) {
            shopRequested = false;
            return true;
        }
        return false;
    }

    public boolean consumeVictoryRequest() {
        if (victoryRequested) {
            victoryRequested = false;
            return true;
        }
        return false;
    }

    public boolean consumeDeathScreenRequest() {
        if (deathScreenRequested) {
            deathScreenRequested = false;
            return true;
        }
        return false;
    }

    public String getPendingDialogSpeaker() { return pendingDialogSpeaker; }
    public String getPendingDialogText() { return pendingDialogText; }
    public String getLastDeathCause() { return lastDeathCause; }
    public String getLastDeathSpStatus() { return lastDeathSpStatus; }
    public int getCheckpointMapId() { return checkpointMapId; }

    @Override
    public boolean isMap1GateUnlocked() { return map1GateUnlocked; }

    @Override
    public boolean isMap3ShortcutUnlocked() { return map3ShortcutUnlocked; }

    @Override
    public boolean isFinalBossDefeated() { return finalBossDefeated; }

    @Override
    public boolean isInBossFight() { return inBossFight; }

    public Boss getActiveBoss() { return activeBoss; }
    public GameMap getCurrentMap() { return currentMap; }
    public PlayableCharacter getPlayer() { return player; }
    public DroppedPoint getActiveDroppedPoint() { return activeDroppedPoint; }
    public List<Projectile> getProjectiles() { return projectiles; }
    public String getNotificationText() { return notificationText; }
    public boolean hasActiveNotification() { return notificationTimer > 0.0; }
    public boolean isWardenDefeated() { return wardenDefeated; }
    public boolean isValkyrieDefeated() { return valkyrieDefeated; }
}