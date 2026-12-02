package core;

import entity.Hazard;
import entity.combat.Projectile;
import entity.player.CyberVanguard;
import entity.player.NeonPhantom;
import entity.player.PlayableCharacter;
import entity.player.TechnoArcanist;
import world.GameMap;
import world.LaserTrap;
import world.MovingPlatform;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class WorldManager implements WorldContext {

    private final Map<Integer, GameMap> maps = new HashMap<>();
    private GameMap currentMap;
    private PlayableCharacter player;
    private final Camera camera;

    private final List<Projectile> projectiles = new ArrayList<>();

    private int checkpointMapId = 1;
    private double checkpointSpawnX = 110.0;
    private double checkpointSpawnY = 520.0;

    private boolean map1GateUnlocked = false;
    private boolean map3ShortcutUnlocked = false;
    private boolean wardenDefeated = false;
    private boolean valkyrieDefeated = false;
    private boolean finalBossDefeated = false;
    private boolean inBossFight = false;

    private double portalCooldown = 0.0;

    private String notificationText = "";
    private double notificationTimer = 0.0;

    public WorldManager(Camera camera) {
        this.camera = camera;
        buildAllFourMaps();
        this.currentMap = maps.get(1);
        this.camera.setMapBounds(currentMap.getWidth(), currentMap.getHeight());
    }

    public void setPlayer(PlayableCharacter player) {
        this.player = player;
        loadMap(checkpointMapId, checkpointSpawnX, checkpointSpawnY, false);
    }

    /**
     * Helper uji sementara Step 5 (sebelum Character Select UI di Step 10).
     */
    public void switchPlayerUnitInPlace(int unitIndex) {
        double px = (player != null) ? player.getX() : checkpointSpawnX;
        double py = (player != null) ? player.getY() : checkpointSpawnY;
        boolean facingRight = (player == null) || player.isFacingRight();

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
        this.player = nextUnit;
        this.projectiles.clear();
        showNotification("UNIT AKTIF: " + nextUnit.getUnitName() + " [" + nextUnit.getRoleName()
            + "]  —  Skill [K]: " + nextUnit.getSkillName() + " (" + nextUnit.getSkillEnergyCost() + " ENG)");
    }

    private void buildAllFourMaps() {
        maps.clear();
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
        m.setDefaultSpawn(110, 520);
        m.configureRightPortal(2, 2280, 500, 440);

        m.addPlatform(new Platform(0, 580, 680, 140));
        m.addPlatform(new Platform(680, 580, 440, 140));
        m.addPlatform(new Platform(830, 490, 180, 22));
        m.addPlatform(new Platform(1240, 560, 520, 160));
        m.addPlatform(new Platform(1410, 470, 200, 22));
        m.addPlatform(new Platform(1880, 560, 520, 160));
        return m;
    }

    private GameMap buildMap2TransitDistrict() {
        GameMap m = new GameMap(
            2, "SEKTOR 2: DISTRIK TRANSISI", 3200, 720,
            new Color(12, 16, 38), new Color(26, 29, 58), new Color(56, 189, 248)
        );
        m.configureLeftPortal(1, 70, 500, 440);
        m.configureRightPortal(3, 3080, 420, 360);

        m.addPlatform(new Platform(0, 560, 560, 160));
        m.addPlatform(new MovingPlatform(620, 540, 170, 24, 910, 540, 130));
        m.addPlatform(new Platform(1120, 540, 620, 180));
        m.addPlatform(new Platform(1360, 448, 260, 22));
        m.addHazard(new LaserTrap(1275, 420, 10, 120, 22, 1.8, 1.5, 0.0));
        m.addHazard(new LaserTrap(1650, 420, 10, 120, 22, 1.8, 1.5, 1.4));

        m.addPlatform(new Platform(1860, 520, 190, 200));
        m.addHazard(new LaserTrap(1950, 405, 10, 115, 22, 1.7, 1.4, 0.7));
        m.addPlatform(new MovingPlatform(2100, 520, 160, 24, 2100, 440, 85));
        m.addPlatform(new Platform(2320, 480, 880, 240));
        return m;
    }

    private GameMap buildMap3TowerCorridor() {
        GameMap m = new GameMap(
            3, "SEKTOR 3: KORIDOR MENARA KENDALI", 3400, 720,
            new Color(17, 15, 34), new Color(36, 22, 52), new Color(168, 85, 247)
        );
        m.configureLeftPortal(2, 70, 520, 460);
        m.configureRightPortal(4, 3280, 480, 420);

        m.addPlatform(new Platform(0, 580, 2240, 140));
        m.addPlatform(new Platform(460, 490, 140, 22));
        m.addPlatform(new Platform(640, 405, 200, 22));
        m.addPlatform(new Platform(900, 360, 460, 24));
        m.addHazard(new LaserTrap(1080, 240, 10, 120, 24, 1.5, 1.5, 0.2));
        m.addHazard(new LaserTrap(1260, 240, 10, 120, 24, 1.5, 1.5, 1.5));

        m.addPlatform(new MovingPlatform(1410, 360, 150, 24, 1650, 360, 145));
        m.addPlatform(new Platform(1840, 380, 280, 24));
        m.addHazard(new LaserTrap(1560, 460, 10, 120, 24, 1.7, 1.4, 0.9));

        m.addPlatform(new Platform(2350, 540, 1050, 180));
        m.addPlatform(new Platform(2660, 448, 170, 20));
        return m;
    }

    private GameMap buildMap4CentralControlRoom() {
        GameMap m = new GameMap(
            4, "SEKTOR 4: RUANG KENDALI UTAMA", 1600, 720,
            new Color(24, 10, 18), new Color(48, 16, 28), new Color(239, 68, 68)
        );
        m.configureLeftPortal(3, 70, 520, 460);

        Platform mainDeck = new Platform(0, 580, 1600, 140);
        mainDeck.setColors(new Color(34, 24, 38), new Color(239, 68, 68), new Color(88, 52, 72));
        m.addPlatform(mainDeck);

        Platform leftLedge = new Platform(480, 488, 150, 20);
        leftLedge.setColors(new Color(44, 30, 48), new Color(248, 113, 113), new Color(100, 60, 82));
        m.addPlatform(leftLedge);

        Platform rightLedge = new Platform(970, 488, 150, 20);
        rightLedge.setColors(new Color(44, 30, 48), new Color(248, 113, 113), new Color(100, 60, 82));
        m.addPlatform(rightLedge);
        return m;
    }

    public void update(double dt, InputHandler input) {
        if (portalCooldown > 0.0) {
            portalCooldown = Math.max(0.0, portalCooldown - dt);
        }
        if (notificationTimer > 0.0) {
            notificationTimer = Math.max(0.0, notificationTimer - dt);
        }

        // 1. Update platform & hazard di map aktif
        currentMap.update(dt);

        if (player == null) {
            return;
        }

        // 2. Update fisika & input pemain
        player.update(dt, input, currentMap.getPlatforms(), currentMap.getWidth(), currentMap.getPitKillY());

        // 3. Ambil proyektil baru & camera shake dari aksi pemain
        List<Projectile> spawned = player.drainPendingProjectiles();
        if (!spawned.isEmpty()) {
            projectiles.addAll(spawned);
        }
        double[] shakeReq = player.consumePendingCameraShake();
        if (shakeReq != null) {
            camera.triggerShake(shakeReq[0], shakeReq[1]);
        }

        // 4. Update seluruh proyektil & cek tabrakan platform/pemain
        updateProjectiles(dt);

        // 5. Cek tabrakan LaserTrap / Hazard
        checkHazardCollisions();

        // 6. Cek kematian
        if (!player.isAlive()) {
            handlePlayerDeath();
            return;
        }

        // 7. Cek transisi portal kiri / kanan
        checkPortalTransitions();

        // 8. Kamera mengikuti pemain
        camera.follow(player, dt);
    }

    private void updateProjectiles(double dt) {
        Iterator<Projectile> it = projectiles.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            p.update(dt);
            p.checkWorldCollision(currentMap.getPlatforms(), currentMap.getWidth());

            // Proyektil musuh melukai pemain
            if (p.isActive() && !p.isFromPlayer() && player.isAlive()
                    && !p.hasHit(player) && p.getBounds().intersects(player.getBounds())) {
                if (!player.isInvincible()) {
                    player.takeDamage(p.getDamage(), p.getKnockbackX());
                    p.markHit(player);
                    camera.triggerShake(4.5, 0.12);
                }
            }

            if (!p.isActive()) {
                it.remove();
            }
        }
    }

    private void checkHazardCollisions() {
        if (!player.isAlive()) {
            return;
        }
        Rectangle2D.Double playerBounds = player.getBounds();
        for (Hazard hazard : currentMap.getHazards()) {
            if (!hazard.isActive()) {
                continue;
            }
            if (playerBounds.intersects(hazard.getBounds())) {
                if (hazard instanceof LaserTrap) {
                    LaserTrap trap = (LaserTrap) hazard;
                    if (!player.isInvincible() && trap.tryConsumeDamageTick()) {
                        player.takeDamage(trap.getHazardDamage(), trap.getKnockbackX(player));
                        camera.triggerShake(5.0, 0.14);
                    }
                } else if (!player.isInvincible()) {
                    player.takeDamage(hazard.getHazardDamage(), hazard.getKnockbackX(player));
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

    private void handlePlayerDeath() {
        String reason = player.didFallIntoPit()
            ? String.format("JATUH KE JURANG LANGIT — lastSafe=(%.0f, %.0f) | Respawn di Sektor %d",
                player.getLastSafeX(), player.getLastSafeY(), checkpointMapId)
            : "CONNECTION TERMINATED — Respawn di Uplink Node Sektor " + checkpointMapId;

        inBossFight = false;
        projectiles.clear();
        showNotification(reason);
        loadMap(checkpointMapId, checkpointSpawnX, checkpointSpawnY, false);
        player.respawnAt(checkpointSpawnX, checkpointSpawnY);
        camera.snapTo(player);
    }

    public void loadMap(int mapId, double spawnX, double spawnY, boolean showBanner) {
        GameMap target = maps.get(mapId);
        if (target == null) {
            return;
        }
        this.currentMap = target;
        this.projectiles.clear();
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

    public void render(Graphics2D g2) {
        currentMap.renderBackground(g2, camera);
        currentMap.renderWorld(g2, camera);
        if (player != null) {
            player.render(g2, camera);
        }
        for (Projectile p : projectiles) {
            p.render(g2, camera);
        }
    }

    // --- Implementasi WorldContext ---

    @Override
    public void activateCheckpoint(int mapId, double spawnX, double spawnY) {
        this.checkpointMapId = mapId;
        this.checkpointSpawnX = spawnX;
        this.checkpointSpawnY = spawnY;
        if (player != null) {
            player.refillAtCheckpoint();
        }
        showNotification("UPLINK NODE DISINKRONKAN — HP, ENERGI & REPAIR KIT PENUH");
    }

    @Override
    public void collectDroppedPoints() {}

    @Override
    public void openDialog(String speaker, String text) {
        showNotification(speaker + ": " + text);
    }

    @Override
    public void openShop() {
        showNotification("TECH-MERCHANT SHOP");
    }

    @Override
    public void unlockMap1Gate() { this.map1GateUnlocked = true; }

    @Override
    public void unlockMap3Shortcut() { this.map3ShortcutUnlocked = true; }

    @Override
    public void enterBossArena() { this.inBossFight = true; }

    @Override
    public void triggerVictory() {
        showNotification("TARGET CAPTURED — OPERASI STRATOS-01 SELESAI!");
    }

    @Override
    public void showNotification(String message) {
        this.notificationText = message;
        this.notificationTimer = 2.8;
    }

    @Override
    public boolean isMap1GateUnlocked() { return map1GateUnlocked; }

    @Override
    public boolean isMap3ShortcutUnlocked() { return map3ShortcutUnlocked; }

    @Override
    public boolean isFinalBossDefeated() { return finalBossDefeated; }

    @Override
    public boolean isInBossFight() { return inBossFight; }

    public GameMap getCurrentMap() { return currentMap; }
    public PlayableCharacter getPlayer() { return player; }
    public List<Projectile> getProjectiles() { return projectiles; }
    public String getNotificationText() { return notificationText; }
    public boolean hasActiveNotification() { return notificationTimer > 0.0; }
    public boolean isWardenDefeated() { return wardenDefeated; }
    public boolean isValkyrieDefeated() { return valkyrieDefeated; }
}