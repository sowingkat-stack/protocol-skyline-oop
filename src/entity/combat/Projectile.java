package entity.combat;

import core.Camera;
import entity.Entity;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Projectile extends Entity {

    public enum Type {
        BOLT,
        CHARGED_BEAM,
        SHOCKWAVE,
        SWEEPING_LASER
    }

    private final Type type;
    private final boolean fromPlayer;
    private final int damage;
    private final double knockbackX;
    private final int energyGainOnHit;
    private final boolean piercing;
    private final boolean ignorePlatforms;

    private final double maxLife;
    private double lifeTimer;

    private final Color glowColor;
    private final Color coreColor;

    // Mencegah serangan piercing melukai target yang sama berulang kali di 60 FPS
    private final Set<Object> hitTargets = new HashSet<>();

    public Projectile(Type type, double x, double y, double width, double height,
                      double vx, double vy, boolean fromPlayer, int damage,
                      double knockbackX, int energyGainOnHit, boolean piercing,
                      boolean ignorePlatforms, double maxLife,
                      Color glowColor, Color coreColor) {
        super(x, y, width, height);
        this.type = type;
        this.vx = vx;
        this.vy = vy;
        this.facingRight = vx >= 0.0;
        this.fromPlayer = fromPlayer;
        this.damage = damage;
        this.knockbackX = knockbackX;
        this.energyGainOnHit = energyGainOnHit;
        this.piercing = piercing;
        this.ignorePlatforms = ignorePlatforms;
        this.maxLife = maxLife;
        this.lifeTimer = maxLife;
        this.glowColor = glowColor;
        this.coreColor = coreColor;
    }

    // --- Factory Methods untuk Skill Pemain & Serangan Musuh/Boss ---

    public static Projectile createArcanistBolt(double x, double y, boolean facingRight, int damage, int energyGain) {
        double speed = facingRight ? 780.0 : -780.0;
        double kb = facingRight ? 180.0 : -180.0;
        return new Projectile(
            Type.BOLT, x, y, 22, 8, speed, 0.0,
            true, damage, kb, energyGain, false, false, 1.35,
            new Color(56, 189, 248), new Color(224, 242, 254)
        );
    }

    public static Projectile createChargedBeam(double originX, double centerY, boolean facingRight, int damage) {
        double beamWidth = 480.0;
        double beamHeight = 26.0;
        double bx = facingRight ? originX : (originX - beamWidth);
        double by = centerY - beamHeight * 0.5;
        double kb = facingRight ? 360.0 : -360.0;
        Projectile beam = new Projectile(
            Type.CHARGED_BEAM, bx, by, beamWidth, beamHeight, 0.0, 0.0,
            true, damage, kb, 0, true, true, 0.28,
            new Color(14, 165, 233), new Color(240, 249, 255)
        );
        beam.setFacingRight(facingRight);
        return beam;
    }

    public static Projectile createEnemyBolt(double x, double y, double vx, double vy, int damage, Color glow) {
        double kb = vx >= 0 ? 220.0 : -220.0;
        return new Projectile(
            Type.BOLT, x, y, 16, 8, vx, vy,
            false, damage, kb, 0, false, false, 2.4,
            glow, new Color(254, 242, 242)
        );
    }

    public static Projectile createFloorShockwave(double x, double floorY, boolean facingRight, int damage) {
        double speed = facingRight ? 540.0 : -540.0;
        double kb = facingRight ? 320.0 : -320.0;
        return new Projectile(
            Type.SHOCKWAVE, x, floorY - 34, 48, 34, speed, 0.0,
            false, damage, kb, 0, true, true, 1.8,
            new Color(239, 68, 68), new Color(254, 202, 202)
        );
    }

    public static Projectile createSweepingLaser(double x, double y, double width, double height,
                                                 boolean facingRight, int damage) {
        double kb = facingRight ? 340.0 : -340.0;
        Projectile laser = new Projectile(
            Type.SWEEPING_LASER, x, y, width, height, 0.0, 0.0,
            false, damage, kb, 0, true, true, 0.34,
            new Color(220, 38, 38), new Color(254, 226, 226)
        );
        laser.setFacingRight(facingRight);
        return laser;
    }

    @Override
    public void update(double dt) {
        if (!active) {
            return;
        }
        x += vx * dt;
        y += vy * dt;
        lifeTimer -= dt;
        if (lifeTimer <= 0.0) {
            active = false;
        }
    }

    public void checkWorldCollision(List<Platform> platforms, double mapWidth) {
        if (!active) {
            return;
        }
        if (!ignorePlatforms) {
            if (x + width < -40 || x > mapWidth + 40) {
                active = false;
                return;
            }
            Rectangle2D.Double bounds = getBounds();
            for (Platform p : platforms) {
                if (p.isSolid() && bounds.intersects(p.getBounds())) {
                    active = false;
                    return;
                }
            }
        }
    }

    public boolean hasHit(Object target) {
        return hitTargets.contains(target);
    }

    public void markHit(Object target) {
        hitTargets.add(target);
        if (!piercing) {
            active = false;
        }
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        if (!active || !camera.isVisible(getBounds())) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        double lifeRatio = Math.max(0.0, Math.min(1.0, lifeTimer / maxLife));

        if (type == Type.CHARGED_BEAM || type == Type.SWEEPING_LASER) {
            int outerH = (int) Math.max(6, Math.round((sh + 14) * (0.45 + 0.55 * lifeRatio)));
            int coreH = (int) Math.max(4, Math.round((sh * 0.55) * lifeRatio));
            int cy = sy + sh / 2;

            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(),
                (int) (135 * lifeRatio)));
            g2.fillRect(sx, cy - outerH / 2, sw, outerH);

            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(),
                (int) (235 * lifeRatio)));
            g2.fillRect(sx, cy - Math.max(4, outerH / 3), sw, Math.max(8, (outerH * 2) / 3));

            g2.setColor(new Color(coreColor.getRed(), coreColor.getGreen(), coreColor.getBlue(),
                (int) (255 * lifeRatio)));
            g2.fillRect(sx, cy - coreH / 2, sw, coreH);

            // Kilatan ujung muzzle di titik tembak
            int muzzleX = facingRight ? sx - 6 : (sx + sw - 12);
            g2.fillRect(muzzleX, cy - outerH / 2 - 4, 18, outerH + 8);
        } else if (type == Type.SHOCKWAVE) {
            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 145));
            g2.fillRect(sx - 4, sy - 4, sw + 8, sh + 4);
            g2.setColor(glowColor);
            g2.fillRect(sx, sy, sw, sh);
            g2.setColor(coreColor);
            g2.fillRect(sx + 8, sy + 6, Math.max(6, sw - 16), Math.max(6, sh - 12));
        } else {
            // Proyektil energi cepat dengan efek ekor (trail)
            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 95));
            int trailX = vx >= 0 ? (sx - 12) : (sx + sw);
            g2.fillRect(trailX, sy + 1, 12, Math.max(4, sh - 2));

            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 180));
            g2.fillRect(sx - 2, sy - 2, sw + 4, sh + 4);

            g2.setColor(glowColor);
            g2.fillRect(sx, sy, sw, sh);

            g2.setColor(coreColor);
            g2.fillRect(sx + 3, sy + 2, Math.max(4, sw - 6), Math.max(2, sh - 4));
        }
    }

    public Type getType() { return type; }
    public boolean isFromPlayer() { return fromPlayer; }
    public int getDamage() { return damage; }
    public double getKnockbackX() { return knockbackX; }
    public int getEnergyGainOnHit() { return energyGainOnHit; }
    public boolean isPiercing() { return piercing; }
}