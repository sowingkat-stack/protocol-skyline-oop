package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

public class Drone extends Enemy {

    private final double patrolMinX;
    private final double patrolMaxX;
    private final double baseHoverY;

    private double bobTimer = 0.0;
    private double aimDirX = -1.0;
    private double aimDirY = 0.2;

    private static final double PATROL_SPEED = 110.0;
    private static final double CHASE_SPEED = 155.0;
    private static final double AGGRO_RANGE = 470.0;
    private static final double PREFERRED_DIST = 200.0;

    private static final double TELEGRAPH_TIME = 0.52;
    private static final double ATTACK_TIME = 0.14;
    private static final double RECOVERY_TIME = 0.85;

    private static final double BOLT_SPEED = 480.0;
    private static final int BOLT_DAMAGE = 16;

    public Drone(double x, double y, double patrolMinX, double patrolMaxX) {
        super(x, y, 38, 28, 50, 22);
        this.patrolMinX = patrolMinX;
        this.patrolMaxX = patrolMaxX;
        this.baseHoverY = y;
        this.facingRight = false;
    }

    @Override
    public String getEnemyName() { return "Recon Drone"; }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        bobTimer += dt * 4.0;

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

        // Melayang di ketinggian taktis (~58px di atas kepala pemain: tetap ancaman udara, adil untuk Anti-Air & Double Jump)
        double desiredY = inRange
            ? Math.max(140.0, Math.min(baseHoverY + 42.0, player.getY() - 58.0))
            : baseHoverY;
        desiredY += Math.sin(bobTimer) * 7.0;
        y += (desiredY - y) * Math.min(1.0, dt * 4.2);

        switch (aiState) {
            case PATROL:
                vx = facingRight ? PATROL_SPEED : -PATROL_SPEED;
                x += vx * dt;
                if (x <= patrolMinX) facingRight = true;
                else if (x + width >= patrolMaxX) facingRight = false;

                if (inRange) {
                    enterState(AIState.CHASE, 0.0);
                }
                break;

            case CHASE:
                if (!inRange) {
                    enterState(AIState.PATROL, 0.0);
                    break;
                }
                facingRight = dx >= 0.0;
                if (Math.abs(dx) > PREFERRED_DIST + 40.0) {
                    vx = facingRight ? CHASE_SPEED : -CHASE_SPEED;
                    x += vx * dt;
                } else if (Math.abs(dx) < PREFERRED_DIST - 55.0) {
                    vx = facingRight ? -CHASE_SPEED * 0.7 : CHASE_SPEED * 0.7;
                    x += vx * dt;
                } else {
                    vx = 0.0;
                    double len = Math.max(1.0, dist);
                    aimDirX = dx / len;
                    aimDirY = dy / len;
                    enterState(AIState.TELEGRAPH, TELEGRAPH_TIME);
                }
                break;

            case TELEGRAPH:
                vx = 0.0;
                if (stateTimer > TELEGRAPH_TIME * 0.40 && dist > 1.0) {
                    facingRight = dx >= 0.0;
                    aimDirX = dx / dist;
                    aimDirY = dy / dist;
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    spawnProjectile(Projectile.createEnemyBolt(
                        getCenterX() - 8, getCenterY() - 4,
                        aimDirX * BOLT_SPEED,
                        aimDirY * BOLT_SPEED,
                        BOLT_DAMAGE,
                        new Color(239, 68, 68)
                    ));
                    enterState(AIState.ATTACK, ATTACK_TIME);
                }
                break;

            case ATTACK:
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(AIState.RECOVERY, RECOVERY_TIME);
                }
                break;

            case RECOVERY:
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(inRange ? AIState.CHASE : AIState.PATROL, 0.0);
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
            g2.setColor(new Color(239, 68, 68, 160));
            g2.drawLine(cx, cy, (int) (cx + aimDirX * 260), (int) (cy + aimDirY * 260));
            g2.setColor(new Color(250, 204, 21));
            g2.drawOval(cx - 16, cy - 16, 32, 32);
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