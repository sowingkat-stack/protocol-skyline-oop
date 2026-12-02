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
 * Control Console Inti Energi Stratos-01 di ujung timur Sektor 4.
 * Hanya dapat diaktifkan setelah Komandan Vex (Mech SOVEREIGN) dikalahkan.
 */
public class ControlConsole implements Interactable {

    private final double x;
    private final double y;
    private final double width = 62.0;
    private final double height = 84.0;

    private boolean unlocked = false;
    private boolean activated = false;
    private double pulseTimer = 0.0;

    public ControlConsole(double x, double floorY) {
        this.x = x;
        this.y = floorY - height;
    }

    public void setUnlocked(boolean unlocked) {
        this.unlocked = unlocked;
    }

    public void resetConsole() {
        this.unlocked = false;
        this.activated = false;
    }

    @Override
    public void updateInteractable(double dt) {
        pulseTimer += dt * 4.5;
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        if (!world.isFinalBossDefeated()) {
            world.showNotification("KONSOL TERKUNCI — Kalahkan Komandan Vex terlebih dahulu!");
            return;
        }
        this.activated = true;
        world.triggerVictory();
    }

    @Override
    public String getPromptText() {
        if (!unlocked) {
            return "Control Console (Terkunci oleh SOVEREIGN)";
        }
        return activated
            ? "Lihat Laporan Operasi Stratos-01"
            : "Aktifkan Control Console (Amankan Inti Stratos-01)";
    }

    @Override
    public boolean canInteract(Entity actor) {
        return actor != null && actor.isActive();
    }

    @Override
    public Rectangle2D.Double getInteractionBounds() {
        return new Rectangle2D.Double(x - 36, y - 18, width + 72, height + 22);
    }

    @Override
    public void renderInteractable(Graphics2D g2, Camera camera) {
        Rectangle2D.Double vis = new Rectangle2D.Double(x - 24, y - 50, width + 48, height + 54);
        if (!camera.isVisible(vis)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        double pulse = 0.5 + 0.5 * Math.sin(pulseTimer);

        Color accent = activated ? new Color(34, 197, 94)
                     : (unlocked ? new Color(45, 212, 191) : new Color(239, 68, 68));

        // Sorotan sinar vertikal saat sudah terbuka & siap diaktifkan
        if (unlocked) {
            g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), (int) (35 + 40 * pulse)));
            g2.fillRect(sx + 8, sy - 80, sw - 16, sh + 80);
        }

        // Badan terminal utama
        g2.setColor(new Color(22, 32, 52));
        g2.fillRect(sx, sy + 18, sw, sh - 18);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(sx, sy + 18, sw - 1, sh - 19);

        // Layar konsol holografik
        g2.setColor(new Color(11, 18, 33));
        g2.fillRect(sx + 6, sy + 24, sw - 12, 28);
        g2.setColor(accent);
        g2.drawRect(sx + 6, sy + 24, sw - 13, 27);

        // Gelombang data pada layar
        int barH = (int) (6 + 12 * pulse);
        g2.fillRect(sx + 12, sy + 48 - barH, 8, barH);
        g2.fillRect(sx + 25, sy + 48 - (20 - barH / 2), 8, 20 - barH / 2);
        g2.fillRect(sx + 38, sy + 48 - barH, 10, barH);

        // Proyeksi inti energi melayang di atas konsol
        int orbY = sy - 8 + (int) Math.round(Math.sin(pulseTimer) * 4.0);
        g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 130));
        g2.fillRect(sx + sw / 2 - 12, orbY - 4, 24, 24);
        g2.setColor(accent);
        g2.fillRect(sx + sw / 2 - 7, orbY + 1, 14, 14);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx + sw / 2 - 3, orbY + 5, 6, 6);

        // Tag status
        g2.setFont(new Font("Consolas", Font.BOLD, 11));
        String tag = activated ? "SECURED" : (unlocked ? "CORE READY" : "LOCKED");
        int tw = tag.length() * 7;
        g2.setColor(new Color(11, 18, 33, 210));
        g2.fillRect(sx + (sw - tw) / 2 - 4, sy - 30, tw + 8, 15);
        g2.setColor(accent);
        g2.drawString(tag, sx + (sw - tw) / 2, sy - 19);
    }
}