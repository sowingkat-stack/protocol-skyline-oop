package world;

import core.Camera;
import core.Difficulty;
import entity.Hazard;
import entity.Interactable;
import entity.enemy.Enemy;

import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

public class GameMap {

    public enum Theme {
        LANDING_ZONE,
        TRANSIT_DISTRICT,
        TOWER_CORRIDOR,
        CONTROL_SANCTUM
    }

    private final int mapId;
    private final String sectorCode;
    private final String sectorName;
    private final String sectorSubtitle;
    private final Theme theme;

    private final double width;
    private final double height;
    private final double pitKillY;

    private final Color skyTopColor;
    private final Color skyBottomColor;
    private final Color skylineAccent;

    private double ambientTime = 0.0;

    private final List<Platform> platforms = new ArrayList<>();
    private final List<Hazard> hazards = new ArrayList<>();
    private final List<Interactable> interactables = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();

    private int leftTargetMapId = -1;
    private int rightTargetMapId = -1;

    private double leftSpawnX = 80.0;
    private double leftSpawnY = 500.0;
    private double rightSpawnX = 100.0;
    private double rightSpawnY = 500.0;

    private double leftPortalY = 460.0;
    private double rightPortalY = 460.0;

    public GameMap(int mapId, String sectorName, double width, double height,
                   Color skyTopColor, Color skyBottomColor, Color skylineAccent) {
        this(mapId, "SECTOR 0" + mapId, sectorName, "Stratos-01 Sector", Theme.LANDING_ZONE,
             width, height, skyTopColor, skyBottomColor, skylineAccent);
    }

    public GameMap(int mapId, String sectorCode, String sectorName, String sectorSubtitle, Theme theme,
                   double width, double height, Color skyTopColor, Color skyBottomColor, Color skylineAccent) {
        this.mapId = mapId;
        this.sectorCode = sectorCode;
        this.sectorName = sectorName;
        this.sectorSubtitle = sectorSubtitle;
        this.theme = theme;
        this.width = width;
        this.height = height;
        this.pitKillY = height + 100.0;
        this.skyTopColor = skyTopColor;
        this.skyBottomColor = skyBottomColor;
        this.skylineAccent = skylineAccent;
    }

    public void addPlatform(Platform platform) { platforms.add(platform); }
    public void addHazard(Hazard hazard) { hazards.add(hazard); }
    public void addInteractable(Interactable interactable) { interactables.add(interactable); }
    public void addEnemy(Enemy enemy) { enemies.add(enemy); }

    public void addGate(SecurityGate gate) {
        platforms.add(gate);
        interactables.add(gate);
    }

    public void applyDifficulty(Difficulty difficulty) {
        for (Enemy enemy : enemies) {
            enemy.applyDifficulty(difficulty);
        }
        for (Hazard hazard : hazards) {
            if (hazard instanceof LaserTrap) {
                ((LaserTrap) hazard).applyDifficulty(difficulty);
            }
        }
    }

    public void resetEnemies() {
        for (Enemy enemy : enemies) {
            enemy.resetToSpawn();
        }
    }

    public void configureLeftPortal(int targetMapId, double spawnX, double spawnY, double portalY) {
        this.leftTargetMapId = targetMapId;
        this.leftSpawnX = spawnX;
        this.leftSpawnY = spawnY;
        this.leftPortalY = portalY;
    }

    public void configureRightPortal(int targetMapId, double spawnX, double spawnY, double portalY) {
        this.rightTargetMapId = targetMapId;
        this.rightSpawnX = spawnX;
        this.rightSpawnY = spawnY;
        this.rightPortalY = portalY;
    }

    public void setDefaultSpawn(double spawnX, double spawnY) {
        this.leftSpawnX = spawnX;
        this.leftSpawnY = spawnY;
    }

    public void update(double dt) {
        ambientTime += dt;
        for (Platform platform : platforms) {
            platform.update(dt);
        }
        for (Hazard hazard : hazards) {
            if (hazard instanceof LaserTrap) {
                ((LaserTrap) hazard).update(dt);
            }
        }
        for (Interactable item : interactables) {
            item.updateInteractable(dt);
        }
    }

    // =========================================================================
    // LATAR BELAKANG UNIK PER SEKTOR
    // =========================================================================

    public void renderBackground(Graphics2D g2, Camera camera) {
        int vw = camera.getViewportWidth();
        int vh = camera.getViewportHeight();

        GradientPaint sky = new GradientPaint(0, 0, skyTopColor, 0, vh, skyBottomColor);
        g2.setPaint(sky);
        g2.fillRect(0, 0, vw, vh);

        switch (theme) {
            case LANDING_ZONE:
                renderLandingZoneBackdrop(g2, camera, vw, vh);
                break;
            case TRANSIT_DISTRICT:
                renderTransitDistrictBackdrop(g2, camera, vw, vh);
                break;
            case TOWER_CORRIDOR:
                renderTowerCorridorBackdrop(g2, camera, vw, vh);
                break;
            case CONTROL_SANCTUM:
                renderControlSanctumBackdrop(g2, camera, vw, vh);
                break;
        }
    }

    // SEKTOR 1: Dek Pendaratan Terbuka — Awan Tebal, Mercusuar, & Dropship Melintas
    private void renderLandingZoneBackdrop(Graphics2D g2, Camera camera, int vw, int vh) {
        double camX = camera.getX();

        // Pendaran cakrawala senja
        GradientPaint horizonGlow = new GradientPaint(
            0, 260, new Color(45, 212, 191, 0),
            0, 520, new Color(45, 212, 191, 48)
        );
        g2.setPaint(horizonGlow);
        g2.fillRect(0, 260, vw, 260);

        // Pulau langit & menara mercusuar jauh
        int farOffset = (int) -(camX * 0.14) % 340;
        for (int bx = farOffset - 340; bx < vw + 340; bx += 340) {
            g2.setColor(new Color(14, 30, 54, 195));
            g2.fillRect(bx + 30, 260, 120, 210);
            g2.fillRect(bx + 185, 195, 58, 280);
            // Antena mercusuar + lampu suar berkedip
            g2.fillRect(bx + 211, 145, 5, 50);
            boolean blink = ((int) (ambientTime * 2.5 + bx) % 2 == 0);
            g2.setColor(blink ? new Color(250, 204, 21, 220) : new Color(45, 212, 191, 120));
            g2.fillRect(bx + 209, 141, 9, 6);
        }

        // Dropship / Pesawat patroli melintas di langit jauh
        int ship1X = (int) ((ambientTime * 58.0 - camX * 0.20) % (vw + 460)) - 180;
        drawDistantDropship(g2, ship1X, 148, 1.0, true);
        int ship2X = vw + 220 - (int) ((ambientTime * 42.0 + camX * 0.15) % (vw + 480));
        drawDistantDropship(g2, ship2X, 228, 0.72, false);

        // Lapisan awan tebal bergerak di bawah kota melayang
        int cloudShift1 = (int) -((camX * 0.22 + ambientTime * 16.0) % 260);
        g2.setColor(new Color(30, 56, 84, 155));
        for (int cx = cloudShift1 - 260; cx < vw + 260; cx += 260) {
            g2.fillOval(cx, 445, 210, 95);
            g2.fillOval(cx + 115, 425, 190, 110);
        }

        int cloudShift2 = (int) -((camX * 0.36 + ambientTime * 26.0) % 300);
        g2.setColor(new Color(22, 44, 72, 190));
        for (int cx = cloudShift2 - 300; cx < vw + 300; cx += 300) {
            g2.fillOval(cx - 20, 515, 250, 130);
            g2.fillOval(cx + 130, 495, 230, 140);
        }

        // Menara pendaratan jarak menengah
        int midOffset = (int) -(camX * 0.34) % 420;
        for (int mx = midOffset - 420; mx < vw + 420; mx += 420) {
            g2.setColor(new Color(18, 34, 60, 215));
            g2.fillRect(mx + 40, 310, 86, 360);
            g2.setColor(new Color(45, 212, 191, 95));
            g2.fillRect(mx + 40, 310, 86, 3);
            g2.fillRect(mx + 54, 340, 58, 4);
            g2.fillRect(mx + 54, 362, 58, 4);
        }
    }

    private void drawDistantDropship(Graphics2D g2, int x, int y, double scale, boolean right) {
        int w = (int) (54 * scale);
        int h = (int) (14 * scale);
        g2.setColor(new Color(18, 34, 58, 220));
        g2.fillRect(x, y, w, h);
        g2.fillRect(x + w / 4, y - h / 2, w / 2, h / 2);
        // Thruster cahaya cyan
        g2.setColor(new Color(56, 189, 248, 210));
        int tx = right ? (x - 10) : (x + w);
        g2.fillRect(tx, y + 3, 10, Math.max(3, h - 6));
    }

    // SEKTOR 2: Distrik Transisi — Papan Reklame Neon & Jalur Monorail Cyber
    private void renderTransitDistrictBackdrop(Graphics2D g2, Camera camera, int vw, int vh) {
        double camX = camera.getX();

        // Pencakar langit rapat dengan papan reklame hologram warna-warni
        int farOffset = (int) -(camX * 0.20) % 260;
        for (int bx = farOffset - 260; bx < vw + 260; bx += 260) {
            g2.setColor(new Color(14, 18, 40, 225));
            g2.fillRect(bx + 8, 120, 96, 540);
            g2.fillRect(bx + 122, 175, 118, 485);

            // Jendela matriks gedung
            g2.setColor(new Color(56, 189, 248, 40));
            for (int wy = 145; wy < 560; wy += 24) {
                g2.fillRect(bx + 20, wy, 72, 4);
            }

            // Papan reklame hologram vertikal (bergantian cyan / magenta / amber)
            int idx = Math.abs((bx / 260) % 3);
            Color neon = (idx == 0) ? new Color(56, 189, 248)
                       : (idx == 1) ? new Color(244, 114, 182)
                       : new Color(250, 204, 21);
            g2.setColor(new Color(neon.getRed(), neon.getGreen(), neon.getBlue(), 45));
            g2.fillRect(bx + 132, 205, 34, 118);
            g2.setColor(new Color(neon.getRed(), neon.getGreen(), neon.getBlue(), 165));
            g2.drawRect(bx + 132, 205, 34, 118);
            for (int ly = 218; ly < 312; ly += 14) {
                g2.fillRect(bx + 138, ly, 22, 4);
            }
        }

        // Jembatan rel monorail melintang di tengah latar (y = 376)
        int railY = 376;
        g2.setColor(new Color(20, 28, 52));
        g2.fillRect(0, railY, vw, 18);
        g2.setColor(new Color(56, 189, 248, 130));
        g2.fillRect(0, railY, vw, 2);
        g2.setColor(new Color(30, 41, 70));
        int pillarOffset = (int) -(camX * 0.38) % 280;
        for (int px = pillarOffset - 280; px < vw + 280; px += 280) {
            g2.fillRect(px, railY + 18, 22, vh - railY);
        }

        // Kereta monorail berkecepatan tinggi melintas berkala
        int cycleW = vw + 1600;
        int trainX = (int) ((ambientTime * 460.0) % cycleW) - 420;
        if (trainX > -420 && trainX < vw + 120) {
            g2.setColor(new Color(30, 41, 59));
            g2.fillRect(trainX, railY - 22, 340, 22);
            g2.setColor(new Color(56, 189, 248, 215));
            g2.fillRect(trainX + 6, railY - 16, 326, 6);
            g2.setColor(new Color(250, 204, 21, 220));
            g2.fillRect(trainX + 332, railY - 14, 10, 8);
            // Ekor cahaya kereta
            g2.setColor(new Color(56, 189, 248, 65));
            g2.fillRect(trainX - 85, railY - 14, 85, 6);
        }

        // Kabut neon biru-ungu di dasar distrik
        GradientPaint abyss = new GradientPaint(
            0, vh - 120, new Color(24, 24, 62, 0),
            0, vh, new Color(8, 10, 24, 235)
        );
        g2.setPaint(abyss);
        g2.fillRect(0, vh - 120, vw, 120);
    }

    // SEKTOR 3: Koridor Menara Kendali — Interior Server, Jendela Badai Petir, & Pipa
    private void renderTowerCorridorBackdrop(Graphics2D g2, Camera camera, int vw, int vh) {
        double camX = camera.getX();

        // Kilatan petir berkala di balik jendela tinggi menara
        double stormPhase = ambientTime % 5.4;
        boolean lightningFlash = (stormPhase > 4.95 && stormPhase < 5.06)
                              || (stormPhase > 5.14 && stormPhase < 5.22);

        // Dinding interior menara + jendela kaca tinggi menampakkan badai luar
        int bayOffset = (int) -(camX * 0.25) % 340;
        for (int bx = bayOffset - 340; bx < vw + 340; bx += 340) {
            // Jendela kaca tinggi
            g2.setColor(lightningFlash ? new Color(168, 85, 247, 130) : new Color(18, 12, 34, 220));
            g2.fillRect(bx + 36, 72, 138, 490);
            g2.setColor(new Color(88, 56, 124, 150));
            g2.drawRect(bx + 36, 72, 138, 490);
            // Kisi jendela
            for (int gy = 140; gy < 540; gy += 68) {
                g2.drawLine(bx + 36, gy, bx + 174, gy);
            }
            if (lightningFlash) {
                g2.setColor(new Color(233, 213, 255, 215));
                g2.drawLine(bx + 92, 80, bx + 78, 195);
                g2.drawLine(bx + 78, 195, bx + 112, 290);
                g2.drawLine(bx + 112, 290, bx + 98, 420);
            }

            // Pilar server raksasa di antara jendela
            g2.setColor(new Color(26, 18, 42, 240));
            g2.fillRect(bx + 206, 56, 98, vh - 56);
            g2.setColor(new Color(62, 42, 92));
            g2.drawRect(bx + 206, 56, 98, vh - 56);

            // LED status rak server berkedip
            for (int ry = 100; ry < 560; ry += 32) {
                boolean activeLed = ((int) (ambientTime * 3.0 + ry + bx) % 3) != 0;
                g2.setColor(activeLed ? new Color(192, 132, 252, 170) : new Color(56, 189, 248, 130));
                g2.fillRect(bx + 220, ry, 28, 4);
                g2.fillRect(bx + 258, ry, 18, 4);
            }
        }

        // Pipa pendingin horizontal di latar belakang
        g2.setColor(new Color(38, 24, 62, 210));
        g2.fillRect(0, 126, vw, 16);
        g2.fillRect(0, 448, vw, 14);
        g2.setColor(new Color(168, 85, 247, 95));
        g2.fillRect(0, 126, vw, 2);
        g2.fillRect(0, 448, vw, 2);
    }

    // SEKTOR 4: Ruang Kendali Utama — Reaktor Inti STRATOS-01 & Sirene Darurat Merah
    private void renderControlSanctumBackdrop(Graphics2D g2, Camera camera, int vw, int vh) {
        double camX = camera.getX();
        double pulse = 0.5 + 0.5 * Math.sin(ambientTime * 3.6);

        // Sorotan sirene darurat merah menyapu latar secara lambat
        int beamShift = (int) (Math.sin(ambientTime * 1.1) * 260);
        g2.setColor(new Color(220, 38, 38, 28));
        int[] polyX1 = { vw / 2 - 220, vw / 2 - 140, vw / 2 + 120 + beamShift, vw / 2 - 40 + beamShift };
        int[] polyY1 = { 0, 0, vh, vh };
        g2.fillPolygon(polyX1, polyY1, 4);

        int[] polyX2 = { vw / 2 + 140, vw / 2 + 220, vw / 2 + 40 - beamShift, vw / 2 - 120 - beamShift };
        g2.fillPolygon(polyX2, polyY1, 4);

        // Pilar kubah ruang kendali
        int colOffset = (int) -(camX * 0.30) % 240;
        for (int cx = colOffset - 240; cx < vw + 240; cx += 240) {
            g2.setColor(new Color(32, 14, 24, 225));
            g2.fillRect(cx, 0, 42, vh);
            g2.setColor(new Color(239, 68, 68, 70));
            g2.fillRect(cx + 19, 60, 4, vh - 120);
        }

        // REAKTOR INTI RAKSASA STRATOS-01 di tengah ruangan (worldX ~ 830)
        int coreX = camera.worldToScreenX(830) + (int) (camX * 0.25);
        int coreY = 290;

        // Saluran energi vertikal dari reaktor ke atap & lantai
        g2.setColor(new Color(239, 68, 68, (int) (45 + 30 * pulse)));
        g2.fillRect(coreX - 38, 0, 76, vh);
        g2.setColor(new Color(254, 202, 202, (int) (70 + 40 * pulse)));
        g2.fillRect(coreX - 10, 0, 20, vh);

        // Cincin pengunci energi berdenyut di sekitar inti
        int r1 = 128 + (int) (pulse * 12);
        int r2 = 94 - (int) (pulse * 8);
        g2.setColor(new Color(239, 68, 68, 55));
        g2.fillOval(coreX - r1, coreY - r1, r1 * 2, r1 * 2);
        g2.setColor(new Color(250, 204, 21, 140));
        g2.drawOval(coreX - r1, coreY - r1, r1 * 2, r1 * 2);
        g2.setColor(new Color(239, 68, 68, 195));
        g2.drawOval(coreX - r2, coreY - r2, r2 * 2, r2 * 2);

        // Bola Inti Energi
        g2.setColor(new Color(220, 38, 38, 220));
        g2.fillOval(coreX - 54, coreY - 54, 108, 108);
        g2.setColor(new Color(254, 226, 226, 225));
        g2.fillOval(coreX - 24, coreY - 24, 48, 48);

        // Lengkung panel atas kubah
        g2.setColor(new Color(24, 10, 18, 240));
        g2.fillRect(0, 0, vw, 42);
        g2.setColor(new Color(239, 68, 68, 145));
        g2.fillRect(0, 42, vw, 3);
    }

    // =========================================================================
    // WORLD & FOREGROUND ATMOSPHERE (Partikel Cuaca, Debu Data, Bara, & Atap)
    // =========================================================================

    public void renderWorld(Graphics2D g2, Camera camera) {
        if (leftTargetMapId > 0) {
            drawAirlockPortal(g2, camera, 0, leftPortalY, "<- SEKTOR " + leftTargetMapId, true);
        }
        if (rightTargetMapId > 0) {
            drawAirlockPortal(g2, camera, width - 34, rightPortalY, "SEKTOR " + rightTargetMapId + " ->", false);
        }

        for (Platform platform : platforms) {
            platform.render(g2, camera);
        }

        for (Hazard hazard : hazards) {
            if (hazard instanceof LaserTrap) {
                ((LaserTrap) hazard).render(g2, camera);
            }
        }

        for (Interactable item : interactables) {
            item.renderInteractable(g2, camera);
        }

        for (Enemy enemy : enemies) {
            if (enemy.isAlive()) {
                enemy.render(g2, camera);
            }
        }
    }

    public void renderForeground(Graphics2D g2, Camera camera) {
        int vw = camera.getViewportWidth();
        int vh = camera.getViewportHeight();

        if (theme == Theme.LANDING_ZONE) {
            // Rintik hujan & angin langit miring halus
            g2.setColor(new Color(186, 230, 253, 55));
            for (int i = 0; i < 42; i++) {
                int rx = (int) ((i * 89 + ambientTime * 240.0) % (vw + 80)) - 40;
                int ry = (int) ((i * 67 + ambientTime * 520.0) % (vh + 60)) - 30;
                g2.drawLine(rx, ry, rx - 7, ry + 18);
            }
        } else if (theme == Theme.TRANSIT_DISTRICT) {
            // Percikan cahaya neon & asap kota melayang
            for (int i = 0; i < 26; i++) {
                int sx = (int) ((i * 113 + ambientTime * (35 + (i % 4) * 14)) % vw);
                int sy = vh - (int) ((i * 53 + ambientTime * (28 + (i % 3) * 18)) % vh);
                g2.setColor((i % 2 == 0) ? new Color(250, 204, 21, 125) : new Color(56, 189, 248, 115));
                g2.fillRect(sx, sy, 3, 3);
            }
        } else if (theme == Theme.TOWER_CORRIDOR) {
            // Rangka langit-langit interior menara + sorotan lampu ungu lembut
            g2.setColor(new Color(14, 10, 26, 235));
            g2.fillRect(0, 0, vw, 26);
            g2.setColor(new Color(168, 85, 247, 130));
            g2.fillRect(0, 26, vw, 2);

            int lampOffset = (int) -(camera.getX() * 0.65) % 360;
            for (int lx = lampOffset - 360; lx < vw + 360; lx += 360) {
                g2.setColor(new Color(192, 132, 252, 22));
                int[] px = { lx + 80, lx + 140, lx + 210, lx + 10 };
                int[] py = { 28, 28, 240, 240 };
                g2.fillPolygon(px, py, 4);
                g2.setColor(new Color(216, 180, 254, 180));
                g2.fillRect(lx + 86, 22, 48, 4);
            }

            // Partikel debu data ungu melayang naik
            g2.setColor(new Color(216, 180, 254, 115));
            for (int i = 0; i < 24; i++) {
                int dx = (int) ((i * 97 + Math.sin(ambientTime + i) * 20 + vw) % vw);
                int dy = vh - (int) ((i * 71 + ambientTime * 26.0) % vh);
                g2.fillRect(dx, dy, 3, 3);
            }
        } else if (theme == Theme.CONTROL_SANCTUM) {
            // Bara energi merah-emas naik dari lantai reaktor
            for (int i = 0; i < 34; i++) {
                int ex = (int) ((i * 83 + Math.sin(ambientTime * 1.8 + i) * 28 + vw) % vw);
                int ey = vh - (int) ((i * 61 + ambientTime * (42 + (i % 4) * 16)) % vh);
                g2.setColor((i % 3 == 0) ? new Color(250, 204, 21, 155) : new Color(239, 68, 68, 155));
                g2.fillRect(ex, ey, 4, 4);
            }
        }
    }

    private void drawAirlockPortal(Graphics2D g2, Camera camera, double wx, double wy, String label, boolean isLeft) {
        Rectangle2D.Double portalRect = new Rectangle2D.Double(wx, wy, 34, 128);
        if (!camera.isVisible(portalRect)) {
            return;
        }
        int sx = camera.worldToScreenX(wx);
        int sy = camera.worldToScreenY(wy);
        double pulse = 0.5 + 0.5 * Math.sin(ambientTime * 5.0);

        // Bingkai baja Airlock
        g2.setColor(new Color(20, 30, 48));
        g2.fillRect(sx - (isLeft ? 0 : 4), sy - 10, 38, 12);
        g2.setColor(skylineAccent);
        g2.drawRect(sx - (isLeft ? 0 : 4), sy - 10, 37, 11);

        // Bidang energi portal berdenyut
        g2.setColor(new Color(skylineAccent.getRed(), skylineAccent.getGreen(), skylineAccent.getBlue(),
            (int) (45 + 45 * pulse)));
        g2.fillRect(sx, sy + 2, 34, 124);
        g2.setColor(new Color(skylineAccent.getRed(), skylineAccent.getGreen(), skylineAccent.getBlue(), 220));
        g2.fillRect(isLeft ? sx : sx + 29, sy + 2, 5, 124);

        // Panah chevron bergerak menunjukkan arah transisi
        int arrowShift = (int) ((ambientTime * 22.0) % 14);
        g2.setFont(new Font("Consolas", Font.BOLD, 15));
        g2.setColor(Color.WHITE);
        String chevron = isLeft ? "<<" : ">>";
        int cx = isLeft ? (sx + 14 - arrowShift / 2) : (sx + 4 + arrowShift / 2);
        g2.drawString(chevron, cx, sy + 68);

        // Label sektor tujuan
        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        int boxW = label.length() * 8 + 14;
        int lx = isLeft ? (sx + 42) : (sx - boxW - 8);
        g2.setColor(new Color(11, 18, 33, 215));
        g2.fillRect(lx, sy + 48, boxW, 22);
        g2.setColor(skylineAccent);
        g2.drawRect(lx, sy + 48, boxW - 1, 21);
        g2.setColor(new Color(240, 253, 250));
        g2.drawString(label, lx + 7, sy + 63);
    }

    public int getMapId() { return mapId; }
    public String getSectorCode() { return sectorCode; }
    public String getSectorName() { return sectorName; }
    public String getSectorSubtitle() { return sectorSubtitle; }
    public Theme getTheme() { return theme; }
    public Color getSkylineAccent() { return skylineAccent; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public double getPitKillY() { return pitKillY; }

    public List<Platform> getPlatforms() { return platforms; }
    public List<Hazard> getHazards() { return hazards; }
    public List<Interactable> getInteractables() { return interactables; }
    public List<Enemy> getEnemies() { return enemies; }

    public int getLeftTargetMapId() { return leftTargetMapId; }
    public int getRightTargetMapId() { return rightTargetMapId; }
    public double getLeftSpawnX() { return leftSpawnX; }
    public double getLeftSpawnY() { return leftSpawnY; }
    public double getRightSpawnX() { return rightSpawnX; }
    public double getRightSpawnY() { return rightSpawnY; }
}