package world;

import core.Camera;
import core.WorldContext;
import entity.Entity;
import entity.Interactable;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public class Checkpoint implements Interactable {

    private final int mapId;
    private final String nodeName;
    private final double x;
    private final double y;
    private final double width = 44.0;
    private final double height = 72.0;

    private final double spawnX;
    private final double spawnY;

    private boolean activeNode = false;
    private double pulseTimer = 0.0;

    public Checkpoint(int mapId, String nodeName, double x, double floorY) {
        this.mapId = mapId;
        this.nodeName = nodeName;
        this.x = x;
        this.y = floorY - height;
        this.spawnX = x + 4.0;
        this.spawnY = floorY - 56.0;
    }

    @Override
    public void updateInteractable(double dt) {
        pulseTimer += dt * 3.6;
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        world.activateCheckpoint(mapId, spawnX, spawnY);
    }

    @Override
    public String getPromptText() {
        return activeNode
            ? "Sinkronkan " + nodeName + " (Rest & Refill)"
            : "Aktifkan " + nodeName + " (Set Respawn)";
    }

    @Override
    public boolean canInteract(Entity actor) {
        return actor != null && actor.isActive();
    }

    @Override
    public Rectangle2D.Double getInteractionBounds() {
        return new Rectangle2D.Double(x - 28, y - 16, width + 56, height + 20);
    }

    @Override
    public void renderInteractable(Graphics2D g2, Camera camera) {
        Rectangle2D.Double bounds = new Rectangle2D.Double(x - 16, y - 20, width + 32, height + 24);
        if (!camera.isVisible(bounds)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        double pulse = 0.5 + 0.5 * Math.sin(pulseTimer);

        // Aura hologram latar
        Color coreColor = activeNode ? new Color(45, 212, 191) : new Color(96, 165, 250);
        int auraAlpha = activeNode ? (int) (45 + 45 * pulse) : (int) (20 + 20 * pulse);
        g2.setColor(new Color(coreColor.getRed(), coreColor.getGreen(), coreColor.getBlue(), auraAlpha));
        g2.fillRect(sx - 10, sy - 8, sw + 20, sh + 8);

        // Pedestal logam Uplink Node
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(sx + 2, sy + sh - 14, sw - 4, 14);
        g2.setColor(new Color(71, 85, 105));
        g2.drawRect(sx + 2, sy + sh - 14, sw - 5, 13);

        // Pilar tengah
        g2.setColor(new Color(15, 23, 42));
        g2.fillRect(sx + 13, sy + 16, sw - 26, sh - 30);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(sx + 13, sy + 16, sw - 27, sh - 31);

        // Inti kristal data menyala
        int orbY = sy + 6 + (int) Math.round(Math.sin(pulseTimer) * 3.0);
        g2.setColor(coreColor);
        g2.fillRect(sx + 16, orbY, 12, 18);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx + 19, orbY + 4, 6, 10);

        // Garis status vertikal di badan pilar
        g2.setColor(activeNode ? new Color(94, 234, 212) : new Color(59, 130, 246));
        g2.fillRect(sx + 20, sy + 28, 4, sh - 46);
    }

    public int getMapId() { return mapId; }
    public String getNodeName() { return nodeName; }
    public double getSpawnX() { return spawnX; }
    public double getSpawnY() { return spawnY; }
    public boolean isActiveNode() { return activeNode; }
    public void setActiveNode(boolean activeNode) { this.activeNode = activeNode; }
}