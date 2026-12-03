package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Recon Drone — Kecerdasan & Pola sesuai Difficulty:
 * - Very Easy/Easy: 2-Shot Double-Tap + Low Swoop (2 bom)
 * - Normal: Predictive 3-Shot Burst + Swoop (3 bom)
 * - Hard+: Evasive Sidestep saat pemain melompat dekat + Spread shot di tembakan akhir
 * - Very Hard/Extreme: Crossfire Swoop (3-4 bom + 3-way spread di akhir lintasan)
 */
public class Drone extends Enemy {

    private enum DronePattern {
        BURST_SHOT,
        SWOOP_BOMB
    }

    private final double patrolMinX;
    private final double patrolMaxX;
    private final double baseHoverY;

    private double bobTimer = 0.0;
    private double aimDirX = -1.0;
    private double aimDirY = 0.2;

    private DronePattern pattern = DronePattern.BURST_SHOT;
    private int cycleCounter = 0;
    private int shotsRemaining = 0;
    private double subTimer = 0.0;
    private double evadeCooldown = 0.0;

    private static final double BASE_PATROL_SPEED = 95.0;
    private static final double BASE_CHASE_SPEED = 135.0;
    private static final double PREFERRED_DIST = 215.0;
    private static final double BASE_BOLT_SPEED = 350.0;

    public Drone(double x, double y, double patrolMinX, double patrolMaxX) {
        super(x, y, 38, 28, 60, 28);
        this.patrolMinX = patrolMinX;
        this.patrolMaxX = patrolMaxX;
        this.baseHoverY = y;
        this.facingRight = false;
    }

    @Override
    public String getEnemyName() { return "Recon Drone"; }

    @Override
    public void resetToSpawn() {
        super.resetToSpawn();
        this.cycleCounter = 0;
        this.shotsRemaining = 0;
        this.subTimer = 0.0;
        this.evadeCooldown = 0.0;
        this.pattern = DronePattern.BURST_SHOT;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        bobTimer += dt * 3.8;
        if (evadeCooldown > 0.0) evadeCooldown = Math.max(0.0, evadeCooldown - dt);

        if (knockbackLockTimer > 0.0) {
            x += vx * dt;
            y += vy * dt * 0.4;
            vx *= 0.88;
            vy *= 0.85;
            clampBounds(mapWidth);
            return;
        }

        double aggroRange = 460.0 + difficulty.getAiTier() * 40.0;
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double dist = Math.hypot(dx, dy);
        boolean inRange = player.isAlive() && dist <= aggroRange;

        double desiredY = inRange
            ? Math.max(130.0, Math.min(baseHoverY + 46.0, player.getY() - 56.0))
            : baseHoverY;
        if (aiState == AIState.ATTACK && pattern == DronePattern.SWOOP_BOMB) {
            desiredY = Math.min(baseHoverY + 54.0, player.getY() - 42.0);
        }
        desiredY += Math.sin(bobTimer) * 6.0;
        y += (desiredY - y) * Math.min(1.0, dt * 4.2);

        switch (aiState) {
            case PATROL:
                double pSpeed = scaledMoveSpeed(BASE_PATROL_SPEED);
                vx = facingRight ? pSpeed : -pSpeed;
                x += vx * dt;
                if (x <= patrolMinX) facingRight = true;
                else if (x + width >= patrolMaxX) facingRight = false;

                if (inRange) {
                    enterState(AIState.CHASE, 0.30);
                }
                break;

            case CHASE:
                if (!inRange) {
                    enterState(AIState.PATROL, 0.0);
                    break;
                }
                facingRight = dx >= 0.0;
                stateTimer = Math.max(0.0, stateTimer - dt);

                // Hard+: Evasive sidestep jika pemain melompat mendekat
                if (difficulty.hasEvasiveAI() && evadeCooldown <= 0.0 && dist < 125.0 && !player.isGrounded()) {
                    double awayDir = (dx >= 0.0) ? -1.0 : 1.0;
                    vx = awayDir * scaledMoveSpeed(260.0);
                    y = Math.max(115.0, y - 28.0);
                    x += vx * dt * 3.0;
                    evadeCooldown = 2.0;
                    break;
                }

                double cSpeed = scaledMoveSpeed(BASE_CHASE_SPEED);
                if (Math.abs(dx) > PREFERRED_DIST + 42.0) {
                    vx = facingRight ? cSpeed : -cSpeed;
                    x += vx * dt;
                } else if (Math.abs(dx) < PREFERRED_DIST - 55.0) {
                    vx = facingRight ? -cSpeed * 0.72 : cSpeed * 0.72;
                    x += vx * dt;
                } else if (stateTimer <= 0.0 || (difficulty.canPunishHeal() && player.isHealing())) {
                    vx = 0.0;
                    double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, scaledProjSpeed(BASE_BOLT_SPEED));
                    aimDirX = aim[0];
                    aimDirY = aim[1];
                    pattern = (cycleCounter % 2 == 1) ? DronePattern.SWOOP_BOMB : DronePattern.BURST_SHOT;
                    cycleCounter++;
                    enterState(AIState.TELEGRAPH, scaledTelegraph(pattern == DronePattern.SWOOP_BOMB ? 0.66 : 0.60));
                }
                break;

            case TELEGRAPH:
                vx = 0.0;
                if (stateTimer > scaledTelegraph(0.60) * 0.42 && dist > 1.0) {
                    facingRight = dx >= 0.0;
                    double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, scaledProjSpeed(BASE_BOLT_SPEED));
                    aimDirX = aim[0];
                    aimDirY = aim[1];
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    if (pattern == DronePattern.BURST_SHOT) {
                        shotsRemaining = (difficulty.getAiTier() >= 2) ? 3 : 2;
                        subTimer = 0.0;
                        double gap = Math.max(0.16, 0.24 - difficulty.getAiTier() * 0.015);
                        enterState(AIState.ATTACK, shotsRemaining * gap + 0.06);
                    } else {
                        vx = (facingRight ? 1.0 : -1.0) * scaledMoveSpeed(265.0);
                        shotsRemaining = (difficulty.getAiTier() >= 5) ? 4
                                       : (difficulty.getAiTier() >= 2 ? 3 : 2);
                        subTimer = 0.14;
                        enterState(AIState.ATTACK, 0.74);
                    }
                }
                break;

            case ATTACK:
                if (pattern == DronePattern.BURST_SHOT) {
                    if (shotsRemaining > 0) {
                        subTimer -= dt;
                        if (subTimer <= 0.0) {
                            double boltSpeed = scaledProjSpeed(BASE_BOLT_SPEED);
                            if (difficulty.getAiTier() >= 3 && player.isAlive()) {
                                double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, boltSpeed);
                                aimDirX = aim[0];
                                aimDirY = aim[1];
                            }
                            if (shotsRemaining == 1 && difficulty.getAiTier() >= 3) {
                                fireSpread(aimDirX, aimDirY, boltSpeed);
                            } else {
                                spawnProjectile(Projectile.createEnemyBolt(
                                    getCenterX() - 8, getCenterY() - 4,
                                    aimDirX * boltSpeed, aimDirY * boltSpeed,
                                    scaledDamage(10), new Color(239, 68, 68)
                                ));
                            }
                            shotsRemaining--;
                            subTimer = Math.max(0.16, 0.24 - difficulty.getAiTier() * 0.015);
                        }
                    }
                } else {
                    x += vx * dt;
                    if (shotsRemaining > 0) {
                        subTimer -= dt;
                        if (subTimer <= 0.0) {
                            spawnProjectile(Projectile.createArcingMortar(
                                getCenterX() - 9, y + height - 4,
                                vx * 0.24, -40.0, scaledDamage(12), new Color(249, 115, 22)
                            ));
                            shotsRemaining--;
                            subTimer = Math.max(0.15, 0.26 - difficulty.getAiTier() * 0.02);
                        }
                    }
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    // Very Hard+: akhiri swoop dengan tembakan 3-way spread ke arah pemain
                    if (pattern == DronePattern.SWOOP_BOMB && difficulty.getAiTier() >= 4 && player.isAlive()) {
                        double boltSpeed = scaledProjSpeed(BASE_BOLT_SPEED);
                        double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, boltSpeed);
                        fireSpread(aim[0], aim[1], boltSpeed);
                    }
                    vx = 0.0;
                    enterState(AIState.RECOVERY, scaledRecovery(1.05));
                }
                break;

            case RECOVERY:
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(inRange ? AIState.CHASE : AIState.PATROL, scaledRecovery(0.35));
                }
                break;
        }

        clampBounds(mapWidth);
    }

    private void fireSpread(double dirX, double dirY, double boltSpeed) {
        double baseA = Math.atan2(dirY, dirX);
        for (double off : new double[] { -0.24, 0.0, 0.24 }) {
            double a = baseA + off;
            spawnProjectile(Projectile.createEnemyBolt(
                getCenterX() - 8, getCenterY() - 4,
                Math.cos(a) * boltSpeed, Math.sin(a) * boltSpeed,
                scaledDamage(10), new Color(248, 113, 113)
            ));
        }
    }

    private void clampBounds(double mapWidth) {
        if (x < 16.0) x = 16.0;
        if (x + width > mapWidth - 16.0) x = mapWidth - width - 16.0;
        if (y < 70.0) y = 70.0;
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
            int cx = sx + sw / 2;
            int cy = sy + sh / 2;
            if (pattern == DronePattern.SWOOP_BOMB) {
                g2.setColor(new Color(249, 115, 22, 165));
                int lx = facingRight ? (sx + sw) : (sx - 180);
                g2.fillRect(lx, cy - 2, 180, 4);
                g2.drawOval(cx - 16, cy - 16, 32, 32);
            } else {
                g2.setColor(new Color(239, 68, 68, 160));
                g2.drawLine(cx, cy, (int) (cx + aimDirX * 260), (int) (cy + aimDirY * 260));
                g2.setColor(new Color(250, 204, 21));
                g2.drawOval(cx - 16, cy - 16, 32, 32);
            }
        }

        g2.setColor(new Color(56, 189, 248, 150));
        g2.fillRect(sx - 4, sy + 2, 10, 4);
        g2.fillRect(sx + sw - 6, sy + 2, 10, 4);

        g2.setColor(new Color(51, 65, 85));
        g2.fillRect(sx + 4, sy + 6, sw - 8, sh - 10);
        g2.setColor(new Color(148, 163, 184));
        g2.drawRect(sx + 4, sy + 6, sw - 9, sh - 11);

        Color eye = (aiState == AIState.TELEGRAPH) ? new Color(250, 204, 21) : new Color(239, 68, 68);
        g2.setColor(eye);
        int eyeX = facingRight ? (sx + sw - 15) : (sx + 9);
        g2.fillRect(eyeX, sy + 12, 7, 7);

        if (hitFlashTimer > 0.0) {
            int alpha = (int) Math.round(235 * (hitFlashTimer / HIT_FLASH_DURATION));
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, alpha))));
            g2.fillRect(sx + 4, sy + 6, sw - 8, sh - 10);
        }

        renderHealthBarAndTelegraph(g2, camera);
    }
}