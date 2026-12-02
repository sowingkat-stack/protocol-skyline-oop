package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Security Turret — Pola Bergantian:
 * 1) 3-Round Rhythm Burst (3 tembakan berirama lambat di sepanjang garis bidik)
 * 2) Twin Split Shot (2 tembakan menyudut atas & bawah untuk memaksa lompat/dodge)
 */
public class Turret extends Enemy {

    private static final double SIGHT_RANGE = 540.0;
    private static final double TELEGRAPH_TIME = 0.68;
    private static final double RECOVERY_TIME = 1.35;

    private static final double BOLT_SPEED = 370.0;
    private static final int BOLT_DAMAGE = 10;

    private double lockedDirX = -1.0;
    private double lockedDirY = 0.0;
    private boolean splitShotNext = false;
    private int burstRemaining = 0;
    private double burstGapTimer = 0.0;

    public Turret(double x, double y) {
        super(x, y, 40, 40, 70, 25);
        this.knockbackImmune = true;
        this.facingRight = false;
    }

    @Override
    public String getEnemyName() { return "Security Turret"; }

    @Override
    public void resetToSpawn() {
        super.resetToSpawn();
        this.splitShotNext = false;
        this.burstRemaining = 0;
        this.burstGapTimer = 0.0;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);

        double muzzleX = getCenterX();
        double muzzleY = y + 14.0;
        double dx = player.getCenterX() - muzzleX;
        double dy = player.getCenterY() - muzzleY;
        double dist = Math.hypot(dx, dy);
        boolean inRange = player.isAlive() && dist <= SIGHT_RANGE && Math.abs(dy) <= 190.0;

        switch (aiState) {
            case PATROL:
                if (inRange) {
                    facingRight = dx >= 0.0;
                    double len = Math.max(1.0, dist);
                    lockedDirX = dx / len;
                    lockedDirY = Math.max(-0.26, Math.min(0.26, dy / len));
                    enterState(AIState.TELEGRAPH, TELEGRAPH_TIME);
                }
                break;

            case CHASE:
                enterState(AIState.PATROL, 0.0);
                break;

            case TELEGRAPH:
                if (stateTimer > TELEGRAPH_TIME * 0.48 && dist > 1.0) {
                    facingRight = dx >= 0.0;
                    lockedDirX = dx / dist;
                    lockedDirY = Math.max(-0.26, Math.min(0.26, dy / dist));
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    if (splitShotNext) {
                        fireSplitShot();
                        splitShotNext = false;
                        enterState(AIState.ATTACK, 0.16);
                    } else {
                        burstRemaining = 3;
                        burstGapTimer = 0.0;
                        splitShotNext = true;
                        enterState(AIState.ATTACK, 0.72);
                    }
                }
                break;

            case ATTACK:
                if (burstRemaining > 0) {
                    burstGapTimer -= dt;
                    if (burstGapTimer <= 0.0) {
                        fireSingleBolt(lockedDirX, lockedDirY);
                        burstRemaining--;
                        burstGapTimer = 0.24;
                    }
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0 && burstRemaining <= 0) {
                    enterState(AIState.RECOVERY, RECOVERY_TIME);
                }
                break;

            case RECOVERY:
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(AIState.PATROL, 0.0);
                }
                break;
        }
    }

    private void fireSingleBolt(double dirX, double dirY) {
        double bx = facingRight ? (x + width + 2) : (x - 18);
        double by = y + 10.0;
        spawnProjectile(Projectile.createEnemyBolt(
            bx, by, dirX * BOLT_SPEED, dirY * BOLT_SPEED,
            BOLT_DAMAGE, new Color(249, 115, 22)
        ));
    }

    private void fireSplitShot() {
        double baseAngle = Math.atan2(lockedDirY, lockedDirX);
        double[] offsets = { -0.22, 0.22 };
        for (double off : offsets) {
            double a = baseAngle + off;
            fireSingleBolt(Math.cos(a), Math.sin(a));
        }
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        if (!isAlive() || !camera.isVisible(getBounds())) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        if (aiState == AIState.TELEGRAPH) {
            int mx = facingRight ? (sx + sw) : sx;
            int my = sy + 14;
            g2.setColor(new Color(250, 204, 21, 155));
            if (splitShotNext) {
                double baseA = Math.atan2(lockedDirY, lockedDirX);
                for (double off : new double[] { -0.22, 0.22 }) {
                    g2.drawLine(mx, my, (int) (mx + Math.cos(baseA + off) * 300), (int) (my + Math.sin(baseA + off) * 300));
                }
            } else {
                g2.drawLine(mx, my, (int) (mx + lockedDirX * 320), (int) (my + lockedDirY * 320));
            }
        }

        g2.setColor(new Color(51, 65, 85));
        g2.fillRect(sx + 4, sy + sh - 12, sw - 8, 12);
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(sx + 10, sy + 18, sw - 20, 12);

        g2.setColor(new Color(71, 85, 105));
        g2.fillRect(sx + 6, sy + 4, sw - 12, 18);
        g2.setColor(new Color(148, 163, 184));
        g2.drawRect(sx + 6, sy + 4, sw - 13, 17);

        int barrelX = facingRight ? (sx + sw - 6) : (sx - 8);
        g2.setColor(new Color(30, 41, 59));
        g2.fillRect(barrelX, sy + 10, 14, 7);

        Color lens = (aiState == AIState.TELEGRAPH) ? new Color(250, 204, 21)
                   : (aiState == AIState.ATTACK ? new Color(239, 68, 68)
                   : (aiState == AIState.RECOVERY ? new Color(100, 116, 139) : new Color(249, 115, 22)));
        g2.setColor(lens);
        g2.fillRect(facingRight ? (sx + sw - 16) : (sx + 10), sy + 9, 6, 6);

        if (hitFlashTimer > 0.0) {
            int alpha = (int) Math.round(235 * (hitFlashTimer / HIT_FLASH_DURATION));
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, alpha))));
            g2.fillRect(sx + 4, sy + 4, sw - 8, sh - 4);
        }

        renderHealthBarAndTelegraph(g2, camera);
    }
}