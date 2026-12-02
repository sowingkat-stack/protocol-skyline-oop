package world;

import core.Camera;
import core.WorldContext;
import entity.Entity;
import entity.Interactable;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/**
 * Single Corpse Run Data Core — menyimpan Skill Points yang terjatuh saat pemain gugur.
 */
public class DroppedPoint implements Interactable {

    private final int mapId;
    private final double x;
    private final double y;
    private final int amount;
    private double pulseTimer = 0.0;

    public DroppedPoint(int mapId, double x, double y, int amount) {
        this.mapId = mapId;
        this.x = x;
        this.y = y;
        this.amount = amount;
    }

    @Override
    public void updateInteractable(double dt) {
        pulseTimer += dt * 4.5;
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        world.collectDroppedPoints();
    }

    @Override
    public String getPromptText() {
        return "Ambil Data Core (" + amount + " SP)";
    }

    @Override
    public boolean canInteract(Entity actor) {
        return actor != null && actor.isActive() && amount > 0;
    }

    @Override
    public Rectangle2D.Double getInteractionBounds() {
        return new Rectangle2D.Double(x - 32, y - 26, 92, 76);
    }

    @Override
    public void renderInteractable(Graphics2D g2, Camera camera) {
        Rectangle2D.Double vis = new Rectangle2D.Double(x - 20, y - 30, 68, 76);
        if (!camera.isVisible(vis)) {
            return;
        }

        int bob = (int) Math.round(Math.sin(pulseTimer) * 4.0);
        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y) + bob;
        double pulse = 0.5 + 0.5 * Math.sin(pulseTimer * 1.4);

        // Sinar vertikal penanda lokasi jatuh
        g2.setColor(new Color(250, 204, 21, (int) (45 + 45 * pulse)));
        g2.fillRect(sx + 6, sy - 46, 16, 86);

        // Inti hologram emas-cyan
        g2.setColor(new Color(250, 204, 21, 140));
        g2.fillRect(sx - 4, sy - 4, 36, 36);
        g2.setColor(new Color(250, 204, 21));
        g2.fillRect(sx + 2, sy + 2, 24, 24);
        g2.setColor(new Color(254, 249, 195));
        g2.fillRect(sx + 8, sy + 8, 12, 12);

        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.setColor(new Color(253, 224, 71));
        g2.drawString(amount + " SP", sx - 6, sy - 12);
    }

    public int getMapId() { return mapId; }
    public int getAmount() { return amount; }
    public double getX() { return x; }
    public double getY() { return y; }
}