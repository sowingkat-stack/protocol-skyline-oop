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

    // Sinyal transisi UI ke GamePanel (Dialog, Shop, Death Screen, Victory)
    private boolean dialogRequested = false;
    private String pendingDialogSpeaker = "";
    private String pendingDialogText = "";
    private boolean shopRequested = false;
    private boolean victoryRequested = false;
    private boolean deathScreenRequested = false;
    private String lastDeathCause = "";
    private String lastDeathSpStatus = "";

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

    /**
     * Mereset seluruh operasi ke Sektor 1 (untuk tombol Restart pada layar Victory).
     */
    public void startNewOperation(int unitIndex) {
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
        syncActiveCheckpointVisuals();

        PlayableCharacter freshUnit;
        switch (unitIndex) {
            case 1: freshUnit = new TechnoArcanist(checkpointSpawnX, checkpointSpawnY); break;
            case 2: freshUnit = new NeonPhantom(checkpointSpawnX, checkpointSpawnY); break;
            default: freshUnit = new CyberVanguard(checkpointSpawnX, checkpointSpawnY); break;
        }
        setPlayer(freshUnit);
        showNotification("UNIT " + freshUnit.getUnitName().toUpperCase() + " DITERJUNKAN — TEMUI KOMANDAN VANCE");
    }

    public void restartOperation() {
        int currentUnitIndex = 0;
        if (player instanceof TechnoArcanist) currentUnitIndex = 1;
        else if (player instanceof NeonPhantom) currentUnitIndex = 2;
        startNewOperation(currentUnitIndex);
        showNotification("OPERASI PROTOCOL: SKYLINE DIMULAI ULANG");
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

    /**
     * Helper uji sementara (hingga layar Character Select hadir di Step 10).
     */
    public void switchPlayerUnitInPlace(int unitIndex) {
        double px = (player != null) ? player.getX() : checkpointSpawnX;
        double py = (player != null) ? player.getY() : checkpointSpawnY;
        boolean facingRight = (player == null) || player.isFacingRight();
        int keepSp = (player != null) ? player.getSkillPoints() : 0;

        PlayableCharacter nextUnit;
        switch (unitIndex) {
            case 2:
                nextUnit = new TechnoArcanist(px, py);
                break;
            case 3:
                nextUnit = new NeonPhantom(px, py);
                break;
            default:
                nextUnit = new CyberVanguard(px, py);
                break;
        }
        nextUnit.setFacingRight(facingRight);
        nextUnit.addSkillPoints(keepSp);
        this.player = nextUnit;
        this.projectiles.clear();
        showNotification("UNIT AKTIF: " + nextUnit.getUnitName() + " [" + nextUnit.getRoleName()
            + "]  —  Skill: " + nextUnit.getSkillName() + " (" + nextUnit.getSkillEnergyCost() + " ENG)");
    }

    private void buildAllFourMaps() {
        maps.clear();
        allCheckpoints.clear();
        maps.put(1, buildMap1LandingZone());
        maps.put(2, buildMap2TransitDistrict());
        maps.put(3, buildMap3TowerCorridor());
        maps.put(4, buildMap4CentralControlRoom());
    }

    private GameMap buildMap1LandingZone() {
        GameMap m = new GameMap(
            1, "SEKTOR 1: ZONA PENDARATAN", 2400, 720,
            new Color(10, 18, 36), new Color(19, 34, 62), new Color(45, 212, 191)
        );
        m.setDefaultSpawn(110, 524);
        m.configureRightPortal(2, 2280, 500, 440);

        m.addPlatform(new Platform(0, 580, 680, 140));
        m.addPlatform(new Platform(680, 580, 440, 140));
        m.addPlatform(new Platform(830, 490, 180, 22));
        m.addPlatform(new Platform(1240, 560, 520, 160));
        m.addPlatform(new Platform(1410, 470, 200, 22));
        m.addPlatform(new Platform(1880, 560, 520, 160));

        Platform bulkhead = new Platform(640, 0, 36, 410);
        bulkhead.setColors(new Color(22, 33, 54), new Color(71, 85, 105), new Color(51, 65, 85));
        m.addPlatform(bulkhead);

        map1Gate = new SecurityGate(640, 410, 36, 170, SecurityGate.GateMode.COMMANDER_LOCKED);
        m.addGate(map1Gate);

        Checkpoint cp1 = new Checkpoint(1, "Uplink Node #1", 180, 580);
        allCheckpoints.add(cp1);
        m.addInteractable(cp1);
        checkpointSpawnX = cp1.getSpawnX();
        checkpointSpawnY = cp1.getSpawnY();

        m.addInteractable(new CommanderNPC(470, 580));

        m.addEnemy(new PatrolAndroid(890, 526, 720, 1080));
        m.addEnemy(new PatrolAndroid(1460, 506, 1265, 1730));
        m.addEnemy(new Drone(1560, 425, 1320, 1720));
        m.addEnemy(new Turret(2140, 520));
        return m;
    }

    private GameMap buildMap2TransitDistrict() {
        GameMap m = new GameMap(
            2, "SEKTOR 2: DISTRIK TRANSISI", 3200, 720,
            new Color(12, 16, 38), new Color(26, 29, 58), new Color(56, 189, 248)
        );
        m.configureLeftPortal(1, 70, 500, 440);
        m.configureRightPortal(3, 3060, 420, 360);

        m.addPlatform(new Platform(0, 560, 560, 160));
        m.addPlatform(new MovingPlatform(620, 540, 170, 24, 910, 540, 130));
        m.addPlatform(new Platform(1120, 540, 620, 180));
        m.addPlatform(new Platform(1360, 448, 260, 22));
        m.addHazard(new LaserTrap(1275, 420, 10, 120, 24, 2.0, 1.35, 0.0));
        m.addHazard(new LaserTrap(1650, 420, 10, 120, 24, 2.0, 1.35, 1.4));

        m.addPlatform(new Platform(1860, 520, 190, 200));
        m.addHazard(new LaserTrap(1950, 405, 10, 115, 24, 1.9, 1.30, 0.7));
        m.addPlatform(new MovingPlatform(2100, 520, 160, 24, 2100, 440, 85));

        Platform bossArena = new Platform(2320, 480, 880, 240);
        bossArena.setColors(new Color(32, 34, 58), new Color(239, 68, 68), new Color(72, 62, 98));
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
        m.addInteractable(new TechMerchantNPC("Kael [Tech-Merchant]", 1475, 448));

        m.addEnemy(new PatrolAndroid(1420, 486, 1305, 1625));
        m.addEnemy(new Drone(1480, 365, 1180, 1700));
        m.addEnemy(new Turret(1690, 500));
        return m;
    }

    private GameMap buildMap3TowerCorridor() {
        GameMap m = new GameMap(
            3, "SEKTOR 3: KORIDOR MENARA KENDALI", 3400, 720,
            new Color(17, 15, 34), new Color(36, 22, 52), new Color(168, 85, 247)
        );
        m.configureLeftPortal(2, 70, 520, 460);
        m.configureRightPortal(4, 3260, 480, 420);

        m.addPlatform(new Platform(0, 580, 2240, 140));
        m.addPlatform(new Platform(460, 490, 140, 22));
        m.addPlatform(new Platform(640, 405, 200, 22));
        m.addPlatform(new Platform(900, 360, 460, 24));
        m.addHazard(new LaserTrap(1080, 240, 10, 120, 26, 1.75, 1.35, 0.2));
        m.addHazard(new LaserTrap(1260, 240, 10, 120, 26, 1.75, 1.35, 1.5));

        m.addPlatform(new MovingPlatform(1410, 360, 150, 24, 1610, 360, 145));
        m.addPlatform(new Platform(1800, 380, 320, 24));
        m.addHazard(new LaserTrap(1560, 460, 10, 120, 26, 1.85, 1.30, 0.9));

        Platform bossArena = new Platform(2350, 540, 1050, 180);
        bossArena.setColors(new Color(34, 24, 52), new Color(192, 132, 252), new Color(84, 56, 114));
        m.addPlatform(bossArena);

        Platform ledgeL = new Platform(2610, 448, 150, 16).setOneWay(true);
        ledgeL.setColors(new Color(44, 30, 68), new Color(216, 180, 254), new Color(98, 68, 132));
        m.addPlatform(ledgeL);

        Platform ledgeR = new Platform(2980, 448, 150, 16).setOneWay(true);
        ledgeR.setColors(new Color(44, 30, 68), new Color(216, 180, 254), new Color(98, 68, 132));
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

        map3ShortcutGate = new SecurityGate(1920, 404, 32, 176, SecurityGate.GateMode.ONE_WAY_EAST_SHORTCUT);
        m.addGate(map3ShortcutGate);

        m.addInteractable(new TechMerchantNPC("Sera [Field Engineer]", 2055, 580));

        m.addEnemy(new PatrolAndroid(840, 526, 620, 1180));
        m.addEnemy(new Turret(1380, 540));
        m.addEnemy(new PatrolAndroid(1740, 526, 1600, 1890));

        m.addEnemy(new PatrolAndroid(1120, 306, 920, 1320));
        m.addEnemy(new Drone(1520, 275, 1360, 1820));
        m.addEnemy(new Turret(2040, 340));
        return m;
    }

    private GameMap buildMap4CentralControlRoom() {
        GameMap m = new GameMap(
            4, "SEKTOR 4: RUANG KENDALI UTAMA", 1600, 720,
            new Color(24, 10, 18), new Color(48, 16, 28), new Color(239, 68, 68)
        );
        m.configureLeftPortal(3, 70, 524, 460);

        // Lantai rata Ruang Kendali Utama
        Platform mainDeck = new Platform(0, 580, 1600, 140);
        mainDeck.setColors(new Color(34, 24, 38), new Color(239, 68, 68), new Color(88, 52, 72));
        m.addPlatform(mainDeck);

        // Dua pijakan taktis samping satu arah (bisa ditembus dari bawah & tidak menghalangi Komandan Vex)
        Platform leftLedge = new Platform(480, 456, 155, 16).setOneWay(true);
        leftLedge.setColors(new Color(44, 30, 48), new Color(248, 113, 113), new Color(100, 60, 82));
        m.addPlatform(leftLedge);

        Platform rightLedge = new Platform(965, 456, 155, 16).setOneWay(true);
        rightLedge.setColors(new Color(44, 30, 48), new Color(248, 113, 113), new Color(100, 60, 82));
        m.addPlatform(rightLedge);

        // Fog Gate di pintu masuk arena (x = 260)
        map4FogGate = new FogGate(260, 0, 28, 580);
        m.addPlatform(map4FogGate);
        m.addInteractable(map4FogGate);

        // Energy Barrier pelindung Control Console di timur (x = 1396)
        vexConsoleBarrier = new EnergyBarrier(1396, 0, 24, 580, true, new Color(239, 68, 68));
        m.addPlatform(vexConsoleBarrier);

        // Final Boss: Komandan Vex — Mech SOVEREIGN
        finalBossVex = new FinalBossVex(1180, 580, 296, 1390);
        m.addEnemy(finalBossVex);

        // Control Console Inti Stratos-01 (x = 1468)
        controlConsole = new ControlConsole(1468, 580);
        m.addInteractable(controlConsole);

        return m;
    }

    public void update(double dt, InputHandler input) {
        if (portalCooldown > 0.0) {
            portalCooldown = Math.max(0.0, portalCooldown - dt);
        }
        if (notificationTimer > 0.0) {
            notificationTimer = Math.max(0.0, notificationTimer - dt);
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
                    continue; // Final Boss dipicu eksplisit melalui Fog Gate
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
            showNotification("MINI-BOSS DIKALAHKAN: WARDEN-02 — BARRIER SEKTOR 3 TERBUKA! (+150 SP)");
        } else if (boss == valkyrieBoss) {
            valkyrieDefeated = true;
            if (valkyrieEntryBarrier != null) valkyrieEntryBarrier.unlock();
            if (valkyrieExitBarrier != null) valkyrieExitBarrier.unlock();
            showNotification("MINI-BOSS DIKALAHKAN: VALKYRIE-07 — BARRIER RUANG KENDALI TERBUKA! (+200 SP)");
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
        if (portalCooldown > 0.0 || inBossFight) {
            return;
        }

        if (currentMap.getRightTargetMapId() > 0 && player.getRight() >= currentMap.getWidth() - 16.0) {
            int nextId = currentMap.getRightTargetMapId();
            GameMap target = maps.get(nextId);
            if (target != null) {
                loadMap(nextId, target.getLeftSpawnX(), target.getLeftSpawnY(), true);
                return;
            }
        }

        if (currentMap.getLeftTargetMapId() > 0 && player.getX() <= 16.0) {
            int prevId = currentMap.getLeftTargetMapId();
            GameMap target = maps.get(prevId);
            if (target != null) {
                loadMap(prevId, target.getRightSpawnX(), target.getRightSpawnY(), true);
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

    /**
     * Dipanggil saat pemain menekan tombol RESPAWN di layar SIGNAL LOST.
     */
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

        this.portalCooldown = 0.35;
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

        g2.setFont(new Font("Consolas", Font.BOLD, 14));
        for (FloatingText ft : floatingTexts) {
            int alpha = (int) Math.max(0, Math.min(255, 255 * (ft.life / ft.maxLife)));
            g2.setColor(new Color(ft.color.getRed(), ft.color.getGreen(), ft.color.getBlue(), alpha));
            g2.drawString(ft.text, camera.worldToScreenX(ft.x), camera.worldToScreenY(ft.y));
        }

        if (nearestInteractable != null && player != null && player.isAlive()) {
            Rectangle2D.Double ib = nearestInteractable.getInteractionBounds();
            String label = "[" + interactKeyLabel + "] " + nearestInteractable.getPromptText();
            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            int pillW = label.length() * 8 + 24;
            int px = camera.worldToScreenX(ib.getCenterX()) - pillW / 2;
            int py = camera.worldToScreenY(ib.y) - 34;

            px = Math.max(12, Math.min(camera.getViewportWidth() - pillW - 12, px));
            py = Math.max(118, py);

            g2.setColor(new Color(11, 18, 33, 232));
            g2.fillRect(px, py, pillW, 26);
            g2.setColor(new Color(45, 212, 191));
            g2.drawRect(px, py, pillW - 1, 25);
            g2.setColor(new Color(240, 253, 250));
            g2.drawString(label, px + 12, py + 17);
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
        // Pindahkan pemain melewati Fog Gate ke dalam Ruang Kendali Utama
        player.setX(322.0);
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

    public String getLastDeathCause() { return lastDeathCause; }
    public String getLastDeathSpStatus() { return lastDeathSpStatus; }
    public int getCheckpointMapId() { return checkpointMapId; }

    public String getPendingDialogSpeaker() { return pendingDialogSpeaker; }
    public String getPendingDialogText() { return pendingDialogText; }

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