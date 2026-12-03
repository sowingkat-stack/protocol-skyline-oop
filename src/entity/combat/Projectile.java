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
        SWEEPING_LASER,
        MORTAR
    }

    private final Type type;
    private final boolean fromPlayer;
    private final int damage;
    private final double knockbackX;
    private final int energyGainOnHit;
    private final boolean piercing;
    private final boolean ignorePlatforms;
    private final double gravity;

    private final double maxLife;
    private double lifeTimer;

    private final Color glowColor;
    private final Color coreColor;

    private final Set<Object> hitTargets = new HashSet<>();

    public Projectile(Type type, double x, double y, double width, double height,
                      double vx, double vy, boolean fromPlayer, int damage,
                      double knockbackX, int energyGainOnHit, boolean piercing,
                      boolean ignorePlatforms, double maxLife,
                      Color glowColor, Color coreColor) {
        this(type, x, y, width, height, vx, vy, 0.0, fromPlayer, damage,
             knockbackX, energyGainOnHit, piercing, ignorePlatforms, maxLife,
             glowColor, coreColor);
    }

    public Projectile(Type type, double x, double y, double width, double height,
                      double vx, double vy, double gravity, boolean fromPlayer, int damage,
                      double knockbackX, int energyGainOnHit, boolean piercing,
                      boolean ignorePlatforms, double maxLife,
                      Color glowColor, Color coreColor) {
        super(x, y, width, height);
        this.type = type;
        this.vx = vx;
        this.vy = vy;
        this.gravity = gravity;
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

    public static Projectile createArcanistBolt(double x, double y, boolean facingRight, int damage, int energyGain) {
        return createArcanistBolt(x, y, facingRight ? 1.0 : -1.0, 0.0, damage, energyGain);
    }

    public static Projectile createArcanistBolt(double x, double y, double dirX, double dirY, int damage, int energyGain) {
        double len = Math.hypot(dirX, dirY);
        double nx = (len > 0.001) ? (dirX / len) : 1.0;
        double ny = (len > 0.001) ? (dirY / len) : 0.0;
        double speed = 760.0;
        double kb = Math.abs(nx) < 0.15 ? 0.0 : (nx >= 0 ? 160.0 : -160.0);

        boolean mostlyVertical = Math.abs(ny) > Math.abs(nx) * 1.4;
        double bw = mostlyVertical ? 10.0 : (Math.abs(ny) > 0.25 ? 14.0 : 22.0);
        double bh = mostlyVertical ? 22.0 : (Math.abs(ny) > 0.25 ? 14.0 : 8.0);

        return new Projectile(
            Type.BOLT, x, y, bw, bh, nx * speed, ny * speed, 0.0,
            true, damage, kb, energyGain, false, false, 0.85,
            new Color(56, 189, 248), new Color(224, 242, 254)
        );
    }

    public static Projectile createChargedBeam(double originX, double centerY, boolean facingRight, int damage) {
        double beamWidth = 480.0;
        double beamHeight = 26.0;
        double bx = facingRight ? originX : (originX - beamWidth);
        double by = centerY - beamHeight * 0.5;
        double kb = facingRight ? 320.0 : -320.0;
        Projectile beam = new Projectile(
            Type.CHARGED_BEAM, bx, by, beamWidth, beamHeight, 0.0, 0.0, 0.0,
            true, damage, kb, 0, true, true, 0.28,
            new Color(14, 165, 233), new Color(240, 249, 255)
        );
        beam.setFacingRight(facingRight);
        return beam;
    }

    public static Projectile createVerticalChargedBeam(double centerX, double originY, int damage) {
        double beamWidth = 34.0;
        double beamHeight = 420.0;
        double bx = centerX - beamWidth * 0.5;
        double by = originY - beamHeight;
        return new Projectile(
            Type.CHARGED_BEAM, bx, by, beamWidth, beamHeight, 0.0, 0.0, 0.0,
            true, damage, 0.0, 0, true, true, 0.28,
            new Color(14, 165, 233), new Color(240, 249, 255)
        );
    }

    public static Projectile createEnemyBolt(double x, double y, double vx, double vy, int damage, Color glow) {
        double kb = vx >= 0 ? 180.0 : -180.0;
        return new Projectile(
            Type.BOLT, x, y, 16, 8, vx, vy, 0.0,
            false, damage, kb, 0, false, false, 2.8,
            glow, new Color(254, 242, 242)
        );
    }

    public static Projectile createArcingMortar(double x, double y, double vx, double vy, int damage, Color glow) {
        double kb = vx >= 0 ? 200.0 : -200.0;
        return new Projectile(
            Type.MORTAR, x, y, 18, 18, vx, vy, 860.0,
            false, damage, kb, 0, false, false, 3.2,
            glow, new Color(254, 249, 195)
        );
    }

    public static Projectile createFloorShockwave(double x, double floorY, boolean facingRight, int damage) {
        return createFloorShockwave(x, floorY, facingRight, damage, 380.0);
    }

    public static Projectile createFloorShockwave(double x, double floorY, boolean facingRight, int damage, double speedMag) {
        double speed = facingRight ? speedMag : -speedMag;
        double kb = facingRight ? 260.0 : -260.0;
        return new Projectile(
            Type.SHOCKWAVE, x, floorY - 30, 44, 30, speed, 0.0, 0.0,
            false, damage, kb, 0, true, true, 2.2,
            new Color(239, 68, 68), new Color(254, 202, 202)
        );
    }

    public static Projectile createSweepingLaser(double x, double y, double width, double height,
                                                 boolean facingRight, int damage) {
        double kb = facingRight ? 280.0 : -280.0;
        Projectile laser = new Projectile(
            Type.SWEEPING_LASER, x, y, width, height, 0.0, 0.0, 0.0,
            false, damage, kb, 0, true, true, 0.36,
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
        if (gravity != 0.0) {
            vy += gravity * dt;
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
            if (x + width < -40 || x > mapWidth + 40 || y + height < -260 || y > 900) {
                active = false;
                return;
            }
            Rectangle2D.Double bounds = getBounds();
            for (Platform p : platforms) {
                if (p.isSolid() && !p.isOneWay() && bounds.intersects(p.getBounds())) {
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
            boolean vertical = sh > sw;
            if (vertical) {
                int outerW = (int) Math.max(8, Math.round((sw + 14) * (0.45 + 0.55 * lifeRatio)));
                int coreW = (int) Math.max(4, Math.round((sw * 0.55) * lifeRatio));
                int cx = sx + sw / 2;

                g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(),
                    (int) (135 * lifeRatio)));
                g2.fillRect(cx - outerW / 2, sy, outerW, sh);

                g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(),
                    (int) (235 * lifeRatio)));
                g2.fillRect(cx - Math.max(4, outerW / 3), sy, Math.max(8, (outerW * 2) / 3), sh);

                g2.setColor(new Color(coreColor.getRed(), coreColor.getGreen(), coreColor.getBlue(),
                    (int) (255 * lifeRatio)));
                g2.fillRect(cx - coreW / 2, sy, coreW, sh);

                g2.fillRect(cx - outerW / 2 - 4, sy + sh - 14, outerW + 8, 18);
            } else {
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

                int muzzleX = facingRight ? sx - 6 : (sx + sw - 12);
                g2.fillRect(muzzleX, cy - outerH / 2 - 4, 18, outerH + 8);
            }
        } else if (type == Type.SHOCKWAVE) {
            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 145));
            g2.fillRect(sx - 4, sy - 4, sw + 8, sh + 4);
            g2.setColor(glowColor);
            g2.fillRect(sx, sy, sw, sh);
            g2.setColor(coreColor);
            g2.fillRect(sx + 8, sy + 6, Math.max(6, sw - 16), Math.max(6, sh - 12));
        } else if (type == Type.MORTAR) {
            // Bola plasma melambung bergravitasi dengan aura melingkar
            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 110));
            g2.fillOval(sx - 5, sy - 5, sw + 10, sh + 10);
            g2.setColor(glowColor);
            g2.fillOval(sx, sy, sw, sh);
            g2.setColor(coreColor);
            g2.fillOval(sx + 4, sy + 4, Math.max(4, sw - 8), Math.max(4, sh - 8));
        } else {
            double speed = Math.hypot(vx, vy);
            if (speed > 1.0) {
                int tx = (int) Math.round(sx - (vx / speed) * 14.0);
                int ty = (int) Math.round(sy - (vy / speed) * 14.0);
                g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 100));
                g2.fillRect(tx, ty, sw, sh);
            }

            g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), 180));
            g2.fillRect(sx - 2, sy - 2, sw + 4, sh + 4);

            g2.setColor(glowColor);
            g2.fillRect(sx, sy, sw, sh);

            g2.setColor(coreColor);
            g2.fillRect(sx + 2, sy + 2, Math.max(4, sw - 4), Math.max(2, sh - 4));
        }
    }

    public Type getType() { return type; }
    public boolean isFromPlayer() { return fromPlayer; }
    public int getDamage() { return damage; }
    public double getKnockbackX() { return knockbackX; }
    public int getEnergyGainOnHit() { return energyGainOnHit; }
    public boolean isPiercing() { return piercing; }
}