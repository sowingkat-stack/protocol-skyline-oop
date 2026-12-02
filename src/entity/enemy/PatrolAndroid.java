package entity.enemy;

import core.Camera;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Red Eclipse Patrol — Pola 2 Variasi Taktis (damage lebih rendah, pola lebih kompleks):
 * 1) 2-Hit Combo Slash (tebasan 1 -> jeda singkat -> lunge slash 2 dengan arah terkunci)
 * 2) Leap Cleave (lompatan pendek dari jarak menengah -> tebasan jatuh)
 */
public class PatrolAndroid extends Enemy {

    private enum MovePattern {
        DOUBLE_COMBO,
        LEAP_CLEAVE
    }

    private final double patrolMinX;
    private final double patrolMaxX;

    private MovePattern pattern = MovePattern.DOUBLE_COMBO;
    private int comboStep = 0;
    private int cycleCounter = 0;

    private static final double PATROL_SPEED = 78.0;
    private static final double CHASE_SPEED = 135.0;
    private static final double AGGRO_RANGE = 350.0;
    private static final double CLOSE_RANGE = 82.0;
    private static final double LEAP_MIN_RANGE = 130.0;
    private static final double LEAP_MAX_RANGE = 225.0;

    public PatrolAndroid(double x, double y, double patrolMinX, double patrolMaxX) {
        super(x, y, 36, 54, 85, 30);
        this.patrolMinX = patrolMinX;
        this.patrolMaxX = patrolMaxX;
        this.facingRight = true;
    }

    @Override
    public String getEnemyName() { return "Red Eclipse Patrol"; }

    @Override
    public void resetToSpawn() {
        super.resetToSpawn();
        this.comboStep = 0;
        this.cycleCounter = 0;
        this.pattern = MovePattern.DOUBLE_COMBO;
    }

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
        boolean playerVisible = player.isAlive() && absDx <= AGGRO_RANGE && dy <= 120.0;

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
                    enterState(AIState.CHASE, 0.25);
                }
                break;

            case CHASE:
                if (!playerVisible) {
                    enterState(AIState.PATROL, 0.0);
                    break;
                }
                facingRight = dx >= 0.0;
                stateTimer = Math.max(0.0, stateTimer - dt);

                if (absDx <= CLOSE_RANGE) {
                    vx = 0.0;
                    pattern = MovePattern.DOUBLE_COMBO;
                    comboStep = 0;
                    enterState(AIState.TELEGRAPH, 0.58);
                } else if (grounded && stateTimer <= 0.0 && absDx >= LEAP_MIN_RANGE && absDx <= LEAP_MAX_RANGE
                        && (cycleCounter % 2 == 1)) {
                    // Leap Cleave jika ada lantai aman di depan
                    double jumpProbe = facingRight ? (x + width + 90) : (x - 90);
                    if (hasFloorAhead(jumpProbe, platforms)) {
                        vx = 0.0;
                        pattern = MovePattern.LEAP_CLEAVE;
                        comboStep = 0;
                        enterState(AIState.TELEGRAPH, 0.64);
                    } else {
                        moveChase(platforms);
                    }
                } else {
                    moveChase(platforms);
                }
                break;

            case TELEGRAPH:
                vx *= 0.78;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    beginAttackStep();
                }
                break;

            case ATTACK:
                if (pattern == MovePattern.DOUBLE_COMBO) {
                    vx *= 0.88;
                }
                stateTimer -= dt;
                updateSlashHitbox();
                if (stateTimer <= 0.0) {
                    if (pattern == MovePattern.DOUBLE_COMBO && comboStep == 0) {
                        // Arah terkunci saat combo ke-2 -> menghindar ke punggung musuh memberi ruang Backstab!
                        comboStep = 1;
                        vx = 0.0;
                        enterState(AIState.TELEGRAPH, 0.34);
                    } else {
                        vx = 0.0;
                        cycleCounter++;
                        enterState(AIState.RECOVERY, 0.96);
                    }
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(playerVisible ? AIState.CHASE : AIState.PATROL, 0.40);
                }
                break;
        }

        resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
        if (aiState == AIState.ATTACK) {
            updateSlashHitbox();
        }
    }

    private void moveChase(List<Platform> platforms) {
        double chaseProbe = facingRight ? (x + width + 10) : (x - 10);
        if (grounded && !hasFloorAhead(chaseProbe, platforms)) {
            vx = 0.0;
        } else {
            vx = facingRight ? CHASE_SPEED : -CHASE_SPEED;
        }
    }

    private void beginAttackStep() {
        playerHitThisAttack = false;
        if (pattern == MovePattern.LEAP_CLEAVE) {
            vx = facingRight ? 245.0 : -245.0;
            vy = -310.0;
            grounded = false;
            activeAttackDamage = 14;
            activeAttackKnockback = facingRight ? 230.0 : -230.0;
            enterState(AIState.ATTACK, 0.32);
        } else if (comboStep == 0) {
            vx = facingRight ? 150.0 : -150.0;
            activeAttackDamage = 11;
            activeAttackKnockback = facingRight ? 160.0 : -160.0;
            enterState(AIState.ATTACK, 0.16);
        } else {
            vx = facingRight ? 225.0 : -225.0;
            activeAttackDamage = 14;
            activeAttackKnockback = facingRight ? 240.0 : -240.0;
            enterState(AIState.ATTACK, 0.19);
        }
        updateSlashHitbox();
    }

    private void updateSlashHitbox() {
        double reachW = (pattern == MovePattern.LEAP_CLEAVE || comboStep == 1) ? 58.0 : 48.0;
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

        g2.setColor(dark);
        g2.fillRect(sx + 4, sy + sh - 13, 10, 13);
        g2.fillRect(sx + sw - 14, sy + sh - 13, 10, 13);

        g2.setColor(body);
        g2.fillRect(sx + 2, sy + 14, sw - 4, sh - 27);
        g2.setColor(dark);
        g2.fillRect(sx + 8, sy + 19, sw - 16, 16);

        g2.setColor(new Color(69, 26, 36));
        g2.fillRect(sx + 5, sy, sw - 10, 15);
        g2.setColor(aiState == AIState.TELEGRAPH ? new Color(250, 204, 21) : new Color(239, 68, 68));
        int visorX = facingRight ? (sx + sw - 15) : (sx + 5);
        g2.fillRect(visorX, sy + 5, 10, 4);

        if (aiState == AIState.TELEGRAPH) {
            g2.setColor(pattern == MovePattern.LEAP_CLEAVE ? new Color(249, 115, 22) : new Color(250, 204, 21));
            int wx = facingRight ? (sx - 4) : (sx + sw - 4);
            g2.fillRect(wx, sy - 8, 8, 30);
            g2.setColor(new Color(254, 240, 138));
            g2.fillRect(wx + 2, sy - 6, 4, 26);
        }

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