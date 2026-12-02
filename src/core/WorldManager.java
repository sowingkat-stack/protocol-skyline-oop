package core;

import entity.Hazard;
import entity.player.PlayableCharacter;
import world.GameMap;
import world.LaserTrap;
import world.MovingPlatform;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.HashMap;
import java.util.Map;

public class WorldManager implements WorldContext {

    private final Map<Integer, GameMap> maps = new HashMap<>();
    private GameMap currentMap;
    private PlayableCharacter player;
    private final Camera camera;

    // Checkpoint aktif (default awal di Map 1)
    private int checkpointMapId = 1;
    private double checkpointSpawnX = 110.0;
    private double checkpointSpawnY = 520.0;

    // Flag permanen dunia Stratos-01 (GDD v2.0)
    private boolean map1GateUnlocked = false;
    private boolean map3ShortcutUnlocked = false;
    private boolean wardenDefeated = false;
    private boolean valkyrieDefeated = false;
    private boolean finalBossDefeated = false;
    private boolean inBossFight = false;

    // Cooldown pindah portal agar tidak ping-pong
    private double portalCooldown = 0.0;

    // Pesan notifikasi HUD singkat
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

    private void buildAllFourMaps() {
        maps.clear();
        maps.put(1, buildMap1LandingZone());
        maps.put(2, buildMap2TransitDistrict());
        maps.put(3, buildMap3TowerCorridor());
        maps.put(4, buildMap4CentralControlRoom());
    }

    // =========================================================================
    // MAP 1 — SEKTOR 1: ZONA PENDARATAN (Width: 2400)
    // Safe Zone (Commander + Checkpoint 1) -> Gerbang -> Latihan Patroli & Lompat
    // =========================================================================
    private GameMap buildMap1LandingZone() {
        GameMap m = new GameMap(
            1, "SEKTOR 1: ZONA PENDARATAN", 2400, 720,
            new Color(10, 18, 36), new Color(19, 34, 62), new Color(45, 212, 191)
        );
        m.setDefaultSpawn(110, 520);
        m.configureRightPortal(2, 2280, 500, 440);

        // Safe Zone Barat (x: 0..680)
        m.addPlatform(new Platform(0, 580, 680, 140));
        // Zona Latihan Awal (x: 680..1120) + ledge atas
        m.addPlatform(new Platform(680, 580, 440, 140));
        m.addPlatform(new Platform(830, 490, 180, 22));
        // Celah jurang pertama (1120..1240 = 120px)
        m.addPlatform(new Platform(1240, 560, 520, 160));
        m.addPlatform(new Platform(1410, 470, 200, 22));
        // Celah jurang kedua (1760..1880 = 120px)
        m.addPlatform(new Platform(1880, 560, 520, 160));

        return m;
    }

    // =========================================================================
    // MAP 2 — SEKTOR 2: DISTRIK TRANSISI (Width: 3200)
    // Checkpoint 2 -> MovingPlatform -> LaserTrap & Ruang Servis Merchant 1 -> Arena WARDEN-02
    // =========================================================================
    private GameMap buildMap2TransitDistrict() {
        GameMap m = new GameMap(
            2, "SEKTOR 2: DISTRIK TRANSISI", 3200, 720,
            new Color(12, 16, 38), new Color(26, 29, 58), new Color(56, 189, 248)
        );
        m.configureLeftPortal(1, 70, 500, 440);
        m.configureRightPortal(3, 3080, 420, 360);

        // Titik Masuk & Checkpoint 2
        m.addPlatform(new Platform(0, 560, 560, 160));
        // Jembatan bergerak melintasi jurang (620..1080)
        m.addPlatform(new MovingPlatform(620, 540, 170, 24, 910, 540, 130));
        // Distrik Tengah + Ruang Servis Tech-Merchant 1 di atas
        m.addPlatform(new Platform(1120, 540, 620, 180));
        m.addPlatform(new Platform(1360, 448, 260, 22));
        // Jebakan Laser Vertikal di Distrik Tengah (staggered timer)
        m.addHazard(new LaserTrap(1275, 420, 10, 120, 22, 1.8, 1.5, 0.0));
        m.addHazard(new LaserTrap(1650, 420, 10, 120, 22, 1.8, 1.5, 1.4));

        // Batu loncatan + Lift Vertikal menuju Arena Mini-Boss 1
        m.addPlatform(new Platform(1860, 520, 190, 200));
        m.addHazard(new LaserTrap(1950, 405, 10, 115, 22, 1.7, 1.4, 0.7));
        m.addPlatform(new MovingPlatform(2100, 520, 160, 24, 2100, 440, 85));

        // Arena Mini-Boss 1: WARDEN-02 (x: 2320..3200, rata 880px)
        m.addPlatform(new Platform(2320, 480, 880, 240));

        return m;
    }

    // =========================================================================
    // MAP 3 — SEKTOR 3: KORIDOR MENARA KENDALI (Width: 3400)
    // Checkpoint 3 -> Jalur Atas Padat + Jalur Bawah Shortcut -> Merchant 2 -> Arena VALKYRIE-07
    // =========================================================================
    private GameMap buildMap3TowerCorridor() {
        GameMap m = new GameMap(
            3, "SEKTOR 3: KORIDOR MENARA KENDALI", 3400, 720,
            new Color(17, 15, 34), new Color(36, 22, 52), new Color(168, 85, 247)
        );
        m.configureLeftPortal(2, 70, 520, 460);
        m.configureRightPortal(4, 3280, 480, 420);

        // Area Masuk & Checkpoint 3 + Koridor Shortcut Bawah (x: 0..2240)
        m.addPlatform(new Platform(0, 580, 2240, 140));

        // Jalur Gauntlet Atas (naik dari x=460, turun di x=2120 dekat Merchant 2 & pintu Shortcut)
        m.addPlatform(new Platform(460, 490, 140, 22));
        m.addPlatform(new Platform(640, 405, 200, 22));
        m.addPlatform(new Platform(900, 360, 460, 24));
        m.addHazard(new LaserTrap(1080, 240, 10, 120, 24, 1.5, 1.5, 0.2));
        m.addHazard(new LaserTrap(1260, 240, 10, 120, 24, 1.5, 1.5, 1.5));

        m.addPlatform(new MovingPlatform(1410, 360, 150, 24, 1650, 360, 145));
        m.addPlatform(new Platform(1840, 380, 280, 24));

        // Laser di koridor bawah (penghalang tambahan di sisi timur jembatan)
        m.addHazard(new LaserTrap(1560, 460, 10, 120, 24, 1.7, 1.4, 0.9));

        // Celah 110px menuju Arena Mini-Boss 2: VALKYRIE-07 + Energy Barrier (x: 2350..3400)
        m.addPlatform(new Platform(2350, 540, 1050, 180));
        m.addPlatform(new Platform(2660, 448, 170, 20)); // Ledge taktis saat menghindari Dive Strike

        return m;
    }

    // =========================================================================
    // MAP 4 — SEKTOR 4: RUANG KENDALI UTAMA (Width: 1600)
    // Fog Gate (x=260) -> Arena Datar Komandan Vex (Mech SOVEREIGN) -> Control Console (x=1460)
    // =========================================================================
    private GameMap buildMap4CentralControlRoom() {
        GameMap m = new GameMap(
            4, "SEKTOR 4: RUANG KENDALI UTAMA", 1600, 720,
            new Color(24, 10, 18), new Color(48, 16, 28), new Color(239, 68, 68)
        );
        m.configureLeftPortal(3, 70, 520, 460);

        // Lantai Ruang Kendali Utama (rata tanpa jurang untuk duel 2 fase yang adil)
        Platform mainDeck = new Platform(0, 580, 1600, 140);
        mainDeck.setColors(new Color(34, 24, 38), new Color(239, 68, 68), new Color(88, 52, 72));
        m.addPlatform(mainDeck);

        // Dua pijakan taktis samping di arena Boss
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

        // 3. Cek tabrakan LaserTrap / Hazard
        checkHazardCollisions();

        // 4. Cek kematian (HP habis atau jatuh jurang)
        if (!player.isAlive()) {
            handlePlayerDeath();
            return;
        }

        // 5. Cek transisi portal kiri / kanan (Backtracking dua arah)
        checkPortalTransitions();

        // 6. Kamera mengikuti pemain dengan map clamping
        camera.follow(player, dt);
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

        // Pindah ke Map Kanan
        if (currentMap.getRightTargetMapId() > 0 && player.getRight() >= currentMap.getWidth() - 16.0) {
            int nextId = currentMap.getRightTargetMapId();
            GameMap target = maps.get(nextId);
            if (target != null) {
                loadMap(nextId, target.getLeftSpawnX(), target.getLeftSpawnY(), true);
                return;
            }
        }

        // Backtracking ke Map Kiri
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
        this.camera.setMapBounds(currentMap.getWidth(), currentMap.getHeight());

        if (player != null) {
            player.setX(spawnX);
            player.setY(spawnY);
            player.setVx(0.0);
            player.setVy(0.0);
            camera.snapTo(player);
        }

        // Reset cooldown tick laser di map baru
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
    }

    // --- Implementasi WorldContext (pondasi lengkap untuk Step 7-9) ---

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
    public void collectDroppedPoints() {
        // Diimplementasikan penuh bersama DroppedPoint di Step 7
    }

    @Override
    public void openDialog(String speaker, String text) {
        showNotification(speaker + ": " + text);
    }

    @Override
    public void openShop() {
        showNotification("TECH-MERCHANT SHOP (Step 7 & 10)");
    }

    @Override
    public void unlockMap1Gate() {
        this.map1GateUnlocked = true;
    }

    @Override
    public void unlockMap3Shortcut() {
        this.map3ShortcutUnlocked = true;
    }

    @Override
    public void enterBossArena() {
        this.inBossFight = true;
    }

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

    // --- Getters ---
    public GameMap getCurrentMap() { return currentMap; }
    public PlayableCharacter getPlayer() { return player; }
    public String getNotificationText() { return notificationText; }
    public boolean hasActiveNotification() { return notificationTimer > 0.0; }
    public boolean isWardenDefeated() { return wardenDefeated; }
    public boolean isValkyrieDefeated() { return valkyrieDefeated; }
}