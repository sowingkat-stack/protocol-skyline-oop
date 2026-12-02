package world;

import core.Camera;
import core.WorldContext;
import entity.Entity;
import entity.Interactable;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/**
 * Gerbang kabut energi (Soulslike Fog Wall) di pintu masuk Ruang Kendali Utama (Sektor 4).
 * Solid untuk mencegah masuk tak sengaja, dan mengunci arena selama duel Final Boss berlangsung.
 */
public class FogGate extends Platform implements Interactable {

    private boolean lockedForFight = false;
    private boolean dissolved = false;
    private double mistTimer = 0.0;

    public FogGate(double x, double y, double width, double height) {
        super(x, y, width, height);
        this.solid = true;
    }

    @Override
    public void update(double dt) {
        mistTimer += dt * 4.2;
    }

    public void lockForBossFight() {
        this.lockedForFight = true;
        this.dissolved = false;
        this.solid = true;
    }

    public void resetGate() {
        this.lockedForFight = false;
        this.dissolved = false;
        this.solid = true;
    }

    public void dissolve() {
        this.lockedForFight = false;
        this.dissolved = true;
        this.solid = false;
    }

    public boolean isDissolved() {
        return dissolved;
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        if (dissolved || lockedForFight || world.isInBossFight() || world.isFinalBossDefeated()) {
            return;
        }
        world.enterBossArena();
    }

    @Override
    public String getPromptText() {
        return "Lintasi Fog Gate — Tantang Komandan Vex";
    }

    @Override
    public boolean canInteract(Entity actor) {
        if (dissolved || lockedForFight || actor == null || !actor.isActive()) {
            return false;
        }
        // Hanya bisa berinteraksi dari sisi barat (pintu masuk)
        return actor.getCenterX() < (x + width * 0.5);
    }

    @Override
    public Rectangle2D.Double getInteractionBounds() {
        return new Rectangle2D.Double(x - 54, y, width + 54, height);
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        Rectangle2D.Double vis = new Rectangle2D.Double(x - 16, y, width + 32, height);
        if (!camera.isVisible(vis)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        // Dudukan emitter lantai
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(sx - 6, sy + sh - 16, sw + 12, 16);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(sx - 6, sy + sh - 16, sw + 11, 15);

        if (dissolved) {
            g2.setColor(new Color(34, 197, 94));
            g2.fillRect(sx + 4, sy + sh - 11, sw - 8, 5);
            return;
        }

        double pulse = 0.5 + 0.5 * Math.sin(mistTimer);
        Color fogBase = lockedForFight ? new Color(220, 38, 38) : new Color(248, 113, 113);

        // Tirai kabut holografik bergelombang
        g2.setColor(new Color(fogBase.getRed(), fogBase.getGreen(), fogBase.getBlue(), (int) (55 + 45 * pulse)));
        g2.fillRect(sx - 8, sy, sw + 16, sh - 16);

        g2.setColor(new Color(fogBase.getRed(), fogBase.getGreen(), fogBase.getBlue(), (int) (135 + 55 * pulse)));
        g2.fillRect(sx + 2, sy, sw - 4, sh - 16);

        // Lapisan kabut bergerak vertikal
        for (int row = 0; row < sh - 24; row += 22) {
            int wave = (int) Math.round(Math.sin(mistTimer + row * 0.08) * 5.0);
            g2.setColor(new Color(254, 226, 226, lockedForFight ? 130 : 165));
            g2.fillRect(sx + 4 + wave, sy + row, Math.max(6, sw - 8), 8);
        }

        g2.setColor(lockedForFight ? new Color(239, 68, 68) : new Color(250, 204, 21));
        g2.fillRect(sx + 4, sy + sh - 11, sw - 8, 5);
    }
}