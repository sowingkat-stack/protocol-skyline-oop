package entity.enemy;

import core.Camera;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

public class PatrolAndroid extends Enemy {

    private final double patrolMinX;
    private final double patrolMaxX;

    private static final double PATROL_SPEED = 92.0;
    private static final double CHASE_SPEED = 165.0;
    private static final double AGGRO_RANGE = 340.0;
    private static final double ATTACK_RANGE = 76.0;

    private static final double TELEGRAPH_TIME = 0.52;
    private static final double ATTACK_TIME = 0.18;
    private static final double RECOVERY_TIME = 0.72;

    private static final int MELEE_DAMAGE = 18;
    private static final double MELEE_KNOCKBACK = 240.0;

    public PatrolAndroid(double x, double y, double patrolMinX, double patrolMaxX) {
        super(x, y, 36, 54, 75, 30);
        this.patrolMinX = patrolMinX;
        this.patrolMaxX = patrolMaxX;
        this.facingRight = true;
    }

    @Override
    public String getEnemyName() { return "Red Eclipse Patrol"; }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);

        if (knockbackLockTimer > 0.0) {
            vx *= 0.88;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            return;
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = Math.abs(player.getCenterY() - getCenterY());
        double absDx = Math.abs(dx);
        boolean playerVisible = player.isAlive() && absDx <= AGGRO_RANGE && dy <= 110.0;

        switch (aiState) {
            case PATROL:
                vx = facingRight ? PATROL_SPEED : -PATROL_SPEED;
                double probeX = facingRight ? (x + width + 6) : (x - 6);
                if (x <= patrolMinX) {
                    facingRight = true;
                } else if (x + width >= patrolMaxX) {
                    facingRight = false;
                } else if (grounded && !hasFloorAhead(probeX, platforms)) {
                    facingRight = !facingRight;
                }

                if (playerVisible) {
                    enterState(AIState.CHASE, 0.0);
                }
                break;

            case CHASE:
                if (!playerVisible) {
                    enterState(AIState.PATROL, 0.0);
                    break;
                }
                facingRight = dx >= 0.0;
                if (absDx <= ATTACK_RANGE) {
                    vx = 0.0;
                    enterState(AIState.TELEGRAPH, TELEGRAPH_TIME);
                } else {
                    double chaseProbe = facingRight ? (x + width + 8) : (x - 8);
                    if (grounded && !hasFloorAhead(chaseProbe, platforms)) {
                        vx = 0.0; // Tahan di tepi jurang
                    } else {
                        vx = facingRight ? CHASE_SPEED : -CHASE_SPEED;
                    }
                }
                break;

            case TELEGRAPH:
                vx *= 0.75;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    // Meluncur ringan ke depan sambil menebas
                    vx = facingRight ? 210.0 : -210.0;
                    activeAttackDamage = MELEE_DAMAGE;
                    activeAttackKnockback = facingRight ? MELEE_KNOCKBACK : -MELEE_KNOCKBACK;
                    playerHitThisAttack = false;
                    updateSlashHitbox();
                    enterState(AIState.ATTACK, ATTACK_TIME);
                    updateSlashHitbox();
                }
                break;

            case ATTACK:
                vx *= 0.88;
                stateTimer -= dt;
                updateSlashHitbox();
                if (stateTimer <= 0.0) {
                    vx = 0.0;
                    enterState(AIState.RECOVERY, RECOVERY_TIME);
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(playerVisible ? AIState.CHASE : AIState.PATROL, 0.0);
                }
                break;
        }

        resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
        if (aiState == AIState.ATTACK) {
            updateSlashHitbox();
        }
    }

    private void updateSlashHitbox() {
        double reachW = 54.0;
        double reachH = 38.0;
        double hx = facingRight ? (x + width - 4) : (x - reachW + 4);
        double hy = y + 8.0;
        activeAttackHitbox = new Rectangle2D.Double(hx, hy, reachW, reachH);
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

        Color body = (aiState == AIState.TELEGRAPH) ? new Color(185, 28, 28)
                   : (aiState == AIState.RECOVERY ? new Color(75, 45, 58) : new Color(127, 29, 29));
        Color dark = new Color(24, 18, 28);

        // Kaki
        g2.setColor(dark);
        g2.fillRect(sx + 4, sy + sh - 13, 10, 13);
        g2.fillRect(sx + sw - 14, sy + sh - 13, 10, 13);

        // Torso
        g2.setColor(body);
        g2.fillRect(sx + 2, sy + 14, sw - 4, sh - 27);
        g2.setColor(dark);
        g2.fillRect(sx + 8, sy + 19, sw - 16, 16);

        // Kepala & Visor merah Red Eclipse
        g2.setColor(new Color(69, 26, 36));
        g2.fillRect(sx + 5, sy, sw - 10, 15);
        g2.setColor(aiState == AIState.TELEGRAPH ? new Color(250, 204, 21) : new Color(239, 68, 68));
        int visorX = facingRight ? (sx + sw - 15) : (sx + 5);
        g2.fillRect(visorX, sy + 5, 10, 4);

        // Senjata baton plasma saat TELEGRAPH (diangkat menyala kuning-merah)
        if (aiState == AIState.TELEGRAPH) {
            g2.setColor(new Color(250, 204, 21));
            int wx = facingRight ? (sx - 4) : (sx + sw - 4);
            g2.fillRect(wx, sy - 6, 8, 28);
            g2.setColor(new Color(254, 240, 138));
            g2.fillRect(wx + 2, sy - 4, 4, 24);
        }

        // Tebasan aktif saat ATTACK
        if (aiState == AIState.ATTACK && activeAttackHitbox != null) {
            int ax = camera.worldToScreenX(activeAttackHitbox.x);
            int ay = camera.worldToScreenY(activeAttackHitbox.y);
            int aw = (int) Math.round(activeAttackHitbox.width);
            int ah = (int) Math.round(activeAttackHitbox.height);
            g2.setColor(new Color(239, 68, 68, 135));
            g2.fillRect(ax, ay, aw, ah);
            g2.setColor(new Color(254, 202, 202));
            g2.drawRect(ax, ay, aw - 1, ah - 1);
        }

        // White Hit-Flash modern saat menerima damage
        if (hitFlashTimer > 0.0) {
            int alpha = (int) Math.round(235 * (hitFlashTimer / HIT_FLASH_DURATION));
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, alpha))));
            g2.fillRect(sx + 5, sy, sw - 10, 15);
            g2.fillRect(sx + 2, sy + 14, sw - 4, sh - 27);
            g2.fillRect(sx + 4, sy + sh - 13, 10, 13);
            g2.fillRect(sx + sw - 14, sy + sh - 13, 10, 13);
        }

        renderHealthBarAndTelegraph(g2, camera);
    }
}