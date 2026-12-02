package world;

import core.Camera;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/**
 * Dinding energi pengunci arena Boss & gerbang progresi antar sektor.
 */
public class EnergyBarrier extends Platform {

    private final Color beamColor;
    private double pulseTimer = 0.0;

    public EnergyBarrier(double x, double y, double width, double height, boolean initiallyLocked, Color beamColor) {
        super(x, y, width, height);
        this.solid = initiallyLocked;
        this.beamColor = beamColor;
    }

    @Override
    public void update(double dt) {
        pulseTimer += dt * 6.0;
    }

    public void lock() {
        this.solid = true;
    }

    public void unlock() {
        this.solid = false;
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        Rectangle2D.Double vis = new Rectangle2D.Double(x - 10, y, width + 20, height);
        if (!camera.isVisible(vis)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        // Dudukan emitter bawah di lantai arena
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(sx - 4, sy + sh - 14, sw + 8, 14);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(sx - 4, sy + sh - 14, sw + 7, 13);

        if (!solid) {
            // LED hijau menandakan barrier nonaktif
            g2.setColor(new Color(34, 197, 94));
            g2.fillRect(sx + 4, sy + sh - 10, sw - 8, 5);
            return;
        }

        double pulse = 0.5 + 0.5 * Math.sin(pulseTimer);
        int outerAlpha = (int) (55 + 45 * pulse);

        // Aura bidang energi
        g2.setColor(new Color(beamColor.getRed(), beamColor.getGreen(), beamColor.getBlue(), outerAlpha));
        g2.fillRect(sx - 4, sy, sw + 8, sh - 14);

        // Inti tirai energi
        g2.setColor(new Color(beamColor.getRed(), beamColor.getGreen(), beamColor.getBlue(), 195));
        g2.fillRect(sx + sw / 2 - 4, sy, 8, sh - 14);

        g2.setColor(new Color(254, 226, 226, 200));
        g2.fillRect(sx + sw / 2 - 1, sy, 2, sh - 14);

        // Garis kisi peringatan bergerak naik
        int shift = (int) ((pulseTimer * 18.0) % 28);
        g2.setColor(new Color(255, 255, 255, 130));
        for (int gy = sy + sh - 22 - shift; gy > sy; gy -= 28) {
            g2.fillRect(sx + 2, gy, sw - 4, 3);
        }

        // LED merah di emitter bawah
        g2.setColor(beamColor);
        g2.fillRect(sx + 4, sy + sh - 10, sw - 8, 5);
    }
}