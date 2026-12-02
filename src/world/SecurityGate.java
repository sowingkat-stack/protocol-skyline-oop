package world;

import core.Camera;
import core.WorldContext;
import entity.Entity;
import entity.Interactable;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/**
 * Gerbang keamanan solid (extends Platform) yang dapat dibuka permanen (implements Interactable).
 * Mendukung gerbang misi Sektor 1 (Commander-locked) dan Shortcut satu arah Sektor 3.
 */
public class SecurityGate extends Platform implements Interactable {

    public enum GateMode {
        COMMANDER_LOCKED,
        ONE_WAY_EAST_SHORTCUT
    }

    private final GateMode mode;
    private boolean unlocked = false;
    private boolean actorOnEastSide = false;
    private double pulseTimer = 0.0;

    public SecurityGate(double x, double y, double width, double height, GateMode mode) {
        super(x, y, width, height);
        this.mode = mode;
    }

    @Override
    public void update(double dt) {
        pulseTimer += dt * 5.0;
    }

    public void unlock() {
        this.unlocked = true;
        this.solid = false;
    }

    public boolean isUnlocked() {
        return unlocked;
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        if (unlocked) {
            return;
        }
        if (mode == GateMode.COMMANDER_LOCKED) {
            world.showNotification("GERBANG TERKUNCI — Temui Komandan di Zona Aman terlebih dahulu!");
        } else if (mode == GateMode.ONE_WAY_EAST_SHORTCUT) {
            if (actor.getCenterX() >= x + width * 0.5) {
                world.unlockMap3Shortcut();
            } else {
                world.showNotification("TERKUNCI DARI SISI TIMUR — Ambil jalur atas untuk membuka pintas!");
            }
        }
    }

    @Override
    public String getPromptText() {
        if (mode == GateMode.COMMANDER_LOCKED) {
            return "Gerbang Sektor 1 (Terkunci)";
        }
        return actorOnEastSide
            ? "Buka Pintu Pintas Koridor (Shortcut)"
            : "Terkunci dari Sisi Timur";
    }

    @Override
    public boolean canInteract(Entity actor) {
        if (unlocked || actor == null) {
            return false;
        }
        actorOnEastSide = actor.getCenterX() >= (x + width * 0.5);
        return true;
    }

    @Override
    public Rectangle2D.Double getInteractionBounds() {
        return new Rectangle2D.Double(x - 42, y, width + 84, height);
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        Rectangle2D.Double bounds = new Rectangle2D.Double(x - 10, y - 10, width + 20, height + 20);
        if (!camera.isVisible(bounds)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        // Dudukan emitter atas & bawah
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(sx - 4, sy, sw + 8, 12);
        g2.fillRect(sx - 4, sy + sh - 12, sw + 8, 12);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(sx - 4, sy, sw + 7, 11);
        g2.drawRect(sx - 4, sy + sh - 12, sw + 7, 11);

        if (unlocked) {
            // Indikator LED hijau saat gerbang sudah terbuka permanen
            g2.setColor(new Color(34, 197, 94));
            g2.fillRect(sx + 4, sy + 3, sw - 8, 5);
            g2.fillRect(sx + 4, sy + sh - 8, sw - 8, 5);
            return;
        }

        // Penghalang energi solid saat terkunci
        double pulse = 0.5 + 0.5 * Math.sin(pulseTimer);
        Color barrierColor = (mode == GateMode.COMMANDER_LOCKED)
            ? new Color(245, 158, 11)
            : new Color(239, 68, 68);

        g2.setColor(new Color(barrierColor.getRed(), barrierColor.getGreen(), barrierColor.getBlue(),
            (int) (60 + 50 * pulse)));
        g2.fillRect(sx + 2, sy + 12, sw - 4, sh - 24);

        g2.setColor(barrierColor);
        g2.fillRect(sx + sw / 2 - 4, sy + 12, 8, sh - 24);

        // Garis kisi energi horizontal
        g2.setColor(new Color(254, 243, 199, 175));
        for (int gy = sy + 24; gy < sy + sh - 18; gy += 22) {
            g2.fillRect(sx + 3, gy, sw - 6, 3);
        }

        // Panel kunci hijau khusus sisi timur untuk Shortcut Sektor 3
        if (mode == GateMode.ONE_WAY_EAST_SHORTCUT) {
            g2.setColor(new Color(34, 197, 94));
            g2.fillRect(sx + sw + 2, sy + sh / 2 - 12, 6, 24);
        }
    }
}