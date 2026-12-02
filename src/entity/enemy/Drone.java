package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Recon Drone — Pola 2 Variasi Taktis:
 * 1) Double-Tap Aimed Shot (2 peluru lambat berjeda 0,25 dtk)
 * 2) Low Swoop Bomb Run (melintas rendah sambil menjatuhkan 2 bom plasma ke bawah -> celah Anti-Air / Melee!)
 */
public class Drone extends Enemy {

    private enum DronePattern {
        DOUBLE_TAP,
        SWOOP_BOMB
    }

    private final double patrolMinX;
    private final double patrolMaxX;
    private final double baseHoverY;

    private double bobTimer = 0.0;
    private double aimDirX = -1.0;
    private double aimDirY = 0.2;

    private DronePattern pattern = DronePattern.DOUBLE_TAP;
    private int cycleCounter = 0;
    private int shotsRemaining = 0;
    private double subTimer = 0.0;

    private static final double PATROL_SPEED = 95.0;
    private static final double CHASE_SPEED = 135.0;
    private static final double AGGRO_RANGE = 460.0;
    private static final double PREFERRED_DIST = 210.0;

    private static final double BOLT_SPEED = 350.0;
    private static final int BOLT_DAMAGE = 10;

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
        this.pattern = DronePattern.DOUBLE_TAP;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        bobTimer += dt * 3.8;

        if (knockbackLockTimer > 0.0) {
            x += vx * dt;
            y += vy * dt * 0.4;
            vx *= 0.88;
            vy *= 0.85;
            clampBounds(mapWidth);
            return;
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double dist = Math.hypot(dx, dy);
        boolean inRange = player.isAlive() && dist <= AGGRO_RANGE;

        double desiredY = inRange
            ? Math.max(140.0, Math.min(baseHoverY + 46.0, player.getY() - 56.0))
            : baseHoverY;
        if (aiState == AIState.ATTACK && pattern == DronePattern.SWOOP_BOMB) {
            desiredY = Math.min(baseHoverY + 54.0, player.getY() - 42.0);
        }
        desiredY += Math.sin(bobTimer) * 6.0;
        y += (desiredY - y) * Math.min(1.0, dt * 4.0);

        switch (aiState) {
            case PATROL:
                vx = facingRight ? PATROL_SPEED : -PATROL_SPEED;
                x += vx * dt;
                if (x <= patrolMinX) facingRight = true;
                else if (x + width >= patrolMaxX) facingRight = false;

                if (inRange) {
                    enterState(AIState.CHASE, 0.35);
                }
                break;

            case CHASE:
                if (!inRange) {
                    enterState(AIState.PATROL, 0.0);
                    break;
                }
                facingRight = dx >= 0.0;
                stateTimer = Math.max(0.0, stateTimer - dt);

                if (Math.abs(dx) > PREFERRED_DIST + 42.0) {
                    vx = facingRight ? CHASE_SPEED : -CHASE_SPEED;
                    x += vx * dt;
                } else if (Math.abs(dx) < PREFERRED_DIST - 55.0) {
                    vx = facingRight ? -CHASE_SPEED * 0.65 : CHASE_SPEED * 0.65;
                    x += vx * dt;
                } else if (stateTimer <= 0.0) {
                    vx = 0.0;
                    double len = Math.max(1.0, dist);
                    aimDirX = dx / len;
                    aimDirY = dy / len;
                    pattern = (cycleCounter % 2 == 1) ? DronePattern.SWOOP_BOMB : DronePattern.DOUBLE_TAP;
                    cycleCounter++;
                    enterState(AIState.TELEGRAPH, pattern == DronePattern.SWOOP_BOMB ? 0.68 : 0.62);
                }
                break;

            case TELEGRAPH:
                vx = 0.0;
                if (stateTimer > 0.28 && dist > 1.0) {
                    facingRight = dx >= 0.0;
                    aimDirX = dx / dist;
                    aimDirY = dy / dist;
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    if (pattern == DronePattern.DOUBLE_TAP) {
                        shotsRemaining = 2;
                        subTimer = 0.0;
                        enterState(AIState.ATTACK, 0.42);
                    } else {
                        vx = facingRight ? 260.0 : -260.0;
                        shotsRemaining = 2;
                        subTimer = 0.16;
                        enterState(AIState.ATTACK, 0.72);
                    }
                }
                break;

            case ATTACK:
                if (pattern == DronePattern.DOUBLE_TAP) {
                    if (shotsRemaining > 0) {
                        subTimer -= dt;
                        if (subTimer <= 0.0) {
                            spawnProjectile(Projectile.createEnemyBolt(
                                getCenterX() - 8, getCenterY() - 4,
                                aimDirX * BOLT_SPEED, aimDirY * BOLT_SPEED,
                                BOLT_DAMAGE, new Color(239, 68, 68)
                            ));
                            shotsRemaining--;
                            subTimer = 0.25;
                        }
                    }
                } else {
                    x += vx * dt;
                    if (shotsRemaining > 0) {
                        subTimer -= dt;
                        if (subTimer <= 0.0) {
                            spawnProjectile(Projectile.createArcingMortar(
                                getCenterX() - 9, y + height - 4,
                                vx * 0.22, -40.0, 12, new Color(249, 115, 22)
                            ));
                            shotsRemaining--;
                            subTimer = 0.28;
                        }
                    }
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    vx = 0.0;
                    enterState(AIState.RECOVERY, 1.05);
                }
                break;

            case RECOVERY:
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(inRange ? AIState.CHASE : AIState.PATROL, 0.35);
                }
                break;
        }

        clampBounds(mapWidth);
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