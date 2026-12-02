package world;

import core.Camera;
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

    private final int mapId;
    private final String sectorName;
    private final double width;
    private final double height;
    private final double pitKillY;

    private final Color skyTopColor;
    private final Color skyBottomColor;
    private final Color skylineAccent;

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
        this.mapId = mapId;
        this.sectorName = sectorName;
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

    public void renderBackground(Graphics2D g2, Camera camera) {
        int vw = camera.getViewportWidth();
        int vh = camera.getViewportHeight();

        GradientPaint sky = new GradientPaint(0, 0, skyTopColor, 0, vh, skyBottomColor);
        g2.setPaint(sky);
        g2.fillRect(0, 0, vw, vh);

        double camX = camera.getX();
        int farOffset = (int) -(camX * 0.18) % 240;
        g2.setColor(new Color(15, 24, 44, 180));
        for (int bx = farOffset - 240; bx < vw + 240; bx += 240) {
            g2.fillRect(bx + 10, 210, 82, 420);
            g2.fillRect(bx + 110, 150, 110, 480);
            g2.setColor(new Color(skylineAccent.getRed(), skylineAccent.getGreen(), skylineAccent.getBlue(), 45));
            for (int wy = 180; wy < 540; wy += 28) {
                g2.fillRect(bx + 124, wy, 82, 3);
            }
            g2.setColor(new Color(15, 24, 44, 180));
        }

        int midOffset = (int) -(camX * 0.35) % 320;
        g2.setColor(new Color(20, 32, 56, 200));
        for (int mx = midOffset - 320; mx < vw + 320; mx += 320) {
            g2.fillRect(mx + 20, 310, 96, 360);
            g2.fillRect(mx + 180, 260, 74, 410);
            g2.setColor(new Color(skylineAccent.getRed(), skylineAccent.getGreen(), skylineAccent.getBlue(), 85));
            g2.fillRect(mx + 20, 310, 96, 2);
            g2.fillRect(mx + 180, 260, 74, 2);
            g2.setColor(new Color(20, 32, 56, 200));
        }

        g2.setColor(new Color(skylineAccent.getRed(), skylineAccent.getGreen(), skylineAccent.getBlue(), 16));
        int gridOffset = (int) -(camX * 0.5) % 64;
        for (int gx = gridOffset; gx < vw; gx += 64) {
            g2.drawLine(gx, 0, gx, vh);
        }

        GradientPaint abyss = new GradientPaint(
            0, vh - 95, new Color(skyBottomColor.getRed(), skyBottomColor.getGreen(), skyBottomColor.getBlue(), 0),
            0, vh, new Color(6, 10, 20, 225)
        );
        g2.setPaint(abyss);
        g2.fillRect(0, vh - 95, vw, 95);
    }

    public void renderWorld(Graphics2D g2, Camera camera) {
        if (leftTargetMapId > 0) {
            drawPortalMarker(g2, camera, 0, leftPortalY, "<- SEKTOR " + leftTargetMapId, true);
        }
        if (rightTargetMapId > 0) {
            drawPortalMarker(g2, camera, width - 26, rightPortalY, "SEKTOR " + rightTargetMapId + " ->", false);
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

    private void drawPortalMarker(Graphics2D g2, Camera camera, double wx, double wy, String label, boolean isLeft) {
        Rectangle2D.Double portalRect = new Rectangle2D.Double(wx, wy, 26, 120);
        if (!camera.isVisible(portalRect)) {
            return;
        }
        int sx = camera.worldToScreenX(wx);
        int sy = camera.worldToScreenY(wy);

        g2.setColor(new Color(45, 212, 191, 55));
        g2.fillRect(sx, sy, 26, 120);
        g2.setColor(new Color(45, 212, 191, 200));
        g2.fillRect(isLeft ? sx : sx + 22, sy, 4, 120);

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(new Color(153, 246, 228));
        int textX = isLeft ? (sx + 34) : (sx - 92);
        g2.drawString(label, textX, sy + 64);
    }

    public int getMapId() { return mapId; }
    public String getSectorName() { return sectorName; }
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