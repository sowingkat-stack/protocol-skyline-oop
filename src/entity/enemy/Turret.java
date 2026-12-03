package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Security Turret — Pola & Kecerdasan AI sesuai Difficulty:
 * - Very Easy/Easy: 3-Round Burst & 2-Way Split
 * - Normal: Predictive Aim + 3-Way Split
 * - Hard: 4-Round Re-Tracking Burst + 3-Way Split
 * - Very Hard/Extreme: 4–5 Round Predictive Burst + 5-Way Fan + Arcing Mortar Anti-Cover
 */
public class Turret extends Enemy {

    private static final double BASE_BOLT_SPEED = 370.0;
    private static final int BASE_BOLT_DAMAGE = 10;

    private double lockedDirX = -1.0;
    private double lockedDirY = 0.0;
    private int attackCycle = 0;
    private int activeMode = 0; // 0 = Burst, 1 = Split/Fan, 2 = Mortar (Very Hard+)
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
        this.attackCycle = 0;
        this.activeMode = 0;
        this.burstRemaining = 0;
        this.burstGapTimer = 0.0;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);

        double sightRange = 540.0 + difficulty.getAiTier() * 45.0;
        double muzzleX = getCenterX();
        double muzzleY = y + 14.0;
        double dx = player.getCenterX() - muzzleX;
        double dy = player.getCenterY() - muzzleY;
        double dist = Math.hypot(dx, dy);
        boolean inRange = player.isAlive() && dist <= sightRange && Math.abs(dy) <= 230.0;

        switch (aiState) {
            case PATROL:
                if (inRange) {
                    facingRight = dx >= 0.0;
                    updateLockedAim(muzzleX, muzzleY, player);
                    int modCount = (difficulty.getAiTier() >= 4) ? 3 : 2;
                    activeMode = attackCycle % modCount;
                    attackCycle++;
                    enterState(AIState.TELEGRAPH, scaledTelegraph(0.68));
                }
                break;

            case CHASE:
                enterState(AIState.PATROL, 0.0);
                break;

            case TELEGRAPH:
                if (stateTimer > scaledTelegraph(0.68) * 0.42 && dist > 1.0) {
                    facingRight = dx >= 0.0;
                    updateLockedAim(muzzleX, muzzleY, player);
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    if (activeMode == 1) {
                        fireSplitOrFan();
                        enterState(AIState.ATTACK, 0.16);
                    } else if (activeMode == 2) {
                        fireSuppressiveMortars(player);
                        enterState(AIState.ATTACK, 0.22);
                    } else {
                        burstRemaining = (difficulty.getAiTier() >= 5) ? 5
                                       : (difficulty.getAiTier() >= 3 ? 4 : 3);
                        burstGapTimer = 0.0;
                        double gap = Math.max(0.14, 0.24 - difficulty.getAiTier() * 0.018);
                        enterState(AIState.ATTACK, burstRemaining * gap + 0.06);
                    }
                }
                break;

            case ATTACK:
                if (burstRemaining > 0) {
                    burstGapTimer -= dt;
                    if (burstGapTimer <= 0.0) {
                        // Hard+: re-track tipis antar peluru dalam 1 burst
                        if (difficulty.getAiTier() >= 3 && player.isAlive()) {
                            facingRight = (player.getCenterX() - muzzleX) >= 0.0;
                            updateLockedAim(muzzleX, muzzleY, player);
                        }
                        fireSingleBolt(lockedDirX, lockedDirY);
                        burstRemaining--;
                        burstGapTimer = Math.max(0.14, 0.24 - difficulty.getAiTier() * 0.018);
                    }
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0 && burstRemaining <= 0) {
                    enterState(AIState.RECOVERY, scaledRecovery(1.35));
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

    private void updateLockedAim(double muzzleX, double muzzleY, PlayableCharacter player) {
        double speed = scaledProjSpeed(BASE_BOLT_SPEED);
        double[] aim = computePredictedAim(muzzleX, muzzleY, player, speed);
        lockedDirX = aim[0];
        lockedDirY = Math.max(-0.42, Math.min(0.42, aim[1]));
    }

    private void fireSingleBolt(double dirX, double dirY) {
        double bx = facingRight ? (x + width + 2) : (x - 18);
        double by = y + 10.0;
        double speed = scaledProjSpeed(BASE_BOLT_SPEED);
        spawnProjectile(Projectile.createEnemyBolt(
            bx, by, dirX * speed, dirY * speed,
            scaledDamage(BASE_BOLT_DAMAGE), new Color(249, 115, 22)
        ));
    }

    private void fireSplitOrFan() {
        double baseAngle = Math.atan2(lockedDirY, lockedDirX);
        double[] offsets;
        if (difficulty.getAiTier() >= 4) {
            offsets = new double[] { -0.34, -0.17, 0.0, 0.17, 0.34 };
        } else if (difficulty.getAiTier() >= 2) {
            offsets = new double[] { -0.22, 0.0, 0.22 };
        } else {
            offsets = new double[] { -0.22, 0.22 };
        }
        for (double off : offsets) {
            double a = baseAngle + off;
            fireSingleBolt(Math.cos(a), Math.sin(a));
        }
    }

    private void fireSuppressiveMortars(PlayableCharacter player) {
        double dx = player.getCenterX() - getCenterX();
        double baseVx = Math.max(-440.0, Math.min(440.0, dx * 0.95));
        int count = (difficulty.getAiTier() >= 5) ? 2 : 1;
        for (int i = 0; i < count; i++) {
            double shift = (count == 2) ? (i == 0 ? -70.0 : 70.0) : 0.0;
            spawnProjectile(Projectile.createArcingMortar(
                getCenterX() - 9, y - 4,
                baseVx + shift, -510.0 - i * 35.0,
                scaledDamage(12), new Color(251, 146, 60)
            ));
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
            g2.setColor(activeMode == 2 ? new Color(249, 115, 22, 185) : new Color(250, 204, 21, 155));
            if (activeMode == 1) {
                double baseA = Math.atan2(lockedDirY, lockedDirX);
                double[] lines = (difficulty.getAiTier() >= 4)
                    ? new double[] { -0.34, 0.0, 0.34 }
                    : (difficulty.getAiTier() >= 2 ? new double[] { -0.22, 0.0, 0.22 } : new double[] { -0.22, 0.22 });
                for (double off : lines) {
                    g2.drawLine(mx, my, (int) (mx + Math.cos(baseA + off) * 300), (int) (my + Math.sin(baseA + off) * 300));
                }
            } else if (activeMode == 2) {
                g2.drawOval(sx + sw / 2 - 14, sy - 20, 28, 16);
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