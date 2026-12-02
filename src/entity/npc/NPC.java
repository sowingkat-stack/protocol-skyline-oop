package entity.npc;

import core.Camera;
import entity.Entity;
import entity.Interactable;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public abstract class NPC extends Entity implements Interactable {

    protected final String npcName;
    protected final String roleTag;
    protected double idleTimer = 0.0;

    public NPC(String npcName, String roleTag, double x, double floorY) {
        super(x, floorY - 56.0, 36.0, 56.0);
        this.npcName = npcName;
        this.roleTag = roleTag;
        this.facingRight = false;
    }

    protected abstract Color getCoatColor();
    protected abstract Color getAccentColor();

    @Override
    public void update(double dt) {
        idleTimer += dt * 3.0;
    }

    @Override
    public void updateInteractable(double dt) {
        update(dt);
    }

    @Override
    public boolean canInteract(Entity actor) {
        if (actor != null) {
            this.facingRight = actor.getCenterX() >= getCenterX();
        }
        return actor != null && actor.isActive();
    }

    @Override
    public Rectangle2D.Double getInteractionBounds() {
        return new Rectangle2D.Double(x - 42, y - 16, width + 84, height + 24);
    }

    @Override
    public void renderInteractable(Graphics2D g2, Camera camera) {
        render(g2, camera);
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        if (!camera.isVisible(getBounds())) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        int breathe = (int) Math.round(Math.sin(idleTimer) * 1.5);

        // Kaki
        g2.setColor(new Color(15, 23, 42));
        g2.fillRect(sx + 5, sy + sh - 14, 10, 14);
        g2.fillRect(sx + sw - 15, sy + sh - 14, 10, 14);

        // Mantel / Jaket NPC
        g2.setColor(getCoatColor());
        g2.fillRect(sx + 2, sy + 15 + breathe, sw - 4, sh - 28);
        g2.setColor(getAccentColor());
        g2.fillRect(sx + 2, sy + 15 + breathe, sw - 4, 4);

        // Kepala & Visor
        g2.setColor(new Color(51, 65, 85));
        g2.fillRect(sx + 6, sy + breathe, sw - 12, 15);
        g2.setColor(getAccentColor());
        int visorX = facingRight ? (sx + sw - 15) : (sx + 6);
        g2.fillRect(visorX, sy + 5 + breathe, 9, 4);

        // Label nama kecil di atas kepala
        g2.setFont(new Font("Consolas", Font.BOLD, 11));
        int textW = roleTag.length() * 7;
        int tx = sx + (sw - textW) / 2;
        g2.setColor(new Color(11, 18, 33, 195));
        g2.fillRect(tx - 4, sy - 20, textW + 8, 15);
        g2.setColor(getAccentColor());
        g2.drawString(roleTag, tx, sy - 9);
    }

    public String getNpcName() { return npcName; }
}