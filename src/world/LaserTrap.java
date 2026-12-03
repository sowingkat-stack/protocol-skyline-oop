package world;

import core.Camera;
import core.Difficulty;
import entity.Hazard;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public class LaserTrap implements Hazard {

    private final double x;
    private final double y;
    private final double width;
    private final double height;

    private final int baseDamage;
    private final double baseOffDuration;
    private final double baseOnDuration;
    private final double initialOffset;

    private int damage;
    private double offDuration;
    private double warningDuration;
    private double onDuration;
    private double cycleDuration;

    private double timer;
    private boolean beamActive = false;
    private boolean warningActive = false;

    private double damageTickCooldown = 0.0;
    private static final double DAMAGE_TICK_INTERVAL = 0.45;

    public LaserTrap(double x, double y, double width, double height,
                     int damage, double offDuration, double onDuration, double initialOffset) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.baseDamage = damage;
        this.baseOffDuration = Math.max(0.5, offDuration);
        this.baseOnDuration = Math.max(0.4, onDuration);
        this.initialOffset = initialOffset;
        applyDifficulty(Difficulty.VERY_EASY);
    }

    public void applyDifficulty(Difficulty difficulty) {
        Difficulty d = (difficulty != null) ? difficulty : Difficulty.VERY_EASY;
        this.damage = d.scaleDamage(baseDamage);
        this.offDuration = Math.max(0.65, baseOffDuration * d.getLaserCycleMult());
        this.warningDuration = Math.max(0.32, d.scaleTelegraph(0.55));
        this.onDuration = baseOnDuration * (1.0 + d.getAiTier() * 0.05);
        this.cycleDuration = this.offDuration + this.warningDuration + this.onDuration;
        this.timer = initialOffset % this.cycleDuration;
        evaluatePhase();
    }

    public void update(double dt) {
        timer = (timer + dt) % cycleDuration;
        evaluatePhase();

        if (damageTickCooldown > 0.0) {
            damageTickCooldown = Math.max(0.0, damageTickCooldown - dt);
        }
    }

    private void evaluatePhase() {
        if (timer < offDuration) {
            warningActive = false;
            beamActive = false;
        } else if (timer < offDuration + warningDuration) {
            warningActive = true;
            beamActive = false;
        } else {
            warningActive = false;
            beamActive = true;
        }
    }

    public boolean tryConsumeDamageTick() {
        if (!beamActive || damageTickCooldown > 0.0) {
            return false;
        }
        damageTickCooldown = DAMAGE_TICK_INTERVAL;
        return true;
    }

    public void resetTickCooldown() {
        damageTickCooldown = 0.0;
    }

    public void render(Graphics2D g2, Camera camera) {
        Rectangle2D.Double bounds = getBounds();
        if (!camera.isVisible(bounds)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        boolean vertical = sh >= sw;

        if (warningActive) {
            g2.setColor(new Color(251, 191, 36, 175));
            if (vertical) {
                g2.fillRect(sx + sw / 2 - 1, sy, 2, sh);
            } else {
                g2.fillRect(sx, sy + sh / 2 - 1, sw, 2);
            }
        }

        if (beamActive) {
            g2.setColor(new Color(239, 68, 68, 95));
            if (vertical) {
                g2.fillRect(sx - 5, sy, sw + 10, sh);
                g2.setColor(new Color(239, 68, 68));
                g2.fillRect(sx, sy, sw, sh);
                g2.setColor(new Color(254, 226, 226));
                g2.fillRect(sx + Math.max(1, sw / 3), sy, Math.max(2, sw / 3), sh);
            } else {
                g2.fillRect(sx, sy - 5, sw, sh + 10);
                g2.setColor(new Color(239, 68, 68));
                g2.fillRect(sx, sy, sw, sh);
                g2.setColor(new Color(254, 226, 226));
                g2.fillRect(sx, sy + Math.max(1, sh / 3), sw, Math.max(2, sh / 3));
            }
        }

        Color ledColor = beamActive ? new Color(239, 68, 68)
                       : (warningActive ? new Color(251, 191, 36) : new Color(56, 189, 248));
        if (vertical) {
            drawEmitter(g2, sx - 6, sy - 8, sw + 12, 10, ledColor);
            drawEmitter(g2, sx - 6, sy + sh - 2, sw + 12, 10, ledColor);
        } else {
            drawEmitter(g2, sx - 8, sy - 6, 10, sh + 12, ledColor);
            drawEmitter(g2, sx + sw - 2, sy - 6, 10, sh + 12, ledColor);
        }
    }

    private void drawEmitter(Graphics2D g2, int ex, int ey, int ew, int eh, Color led) {
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(ex, ey, ew, eh);
        g2.setColor(new Color(100, 116, 139));
        g2.drawRect(ex, ey, ew - 1, eh - 1);
        g2.setColor(led);
        g2.fillRect(ex + 3, ey + 3, Math.max(2, ew - 6), Math.max(2, eh - 6));
    }

    @Override
    public int getHazardDamage() { return damage; }

    @Override
    public boolean isActive() { return beamActive; }

    @Override
    public Rectangle2D.Double getBounds() {
        return new Rectangle2D.Double(x, y, width, height);
    }
}