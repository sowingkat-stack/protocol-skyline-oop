package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Red Eclipse Patrol — Kecerdasan & Pola Berkembang sesuai Difficulty:
 * - Very Easy / Easy: 2-Hit Combo + Leap Cleave
 * - Normal+: Heal-Punish Leap
 * - Hard+: 3-Hit Combo + Mid-Combo Tracking (berbalik arah di tengah kombo)
 * - Very Hard / Extreme: Plasma Wave Finisher di hit terakhir & Tactical Backstep Counter
 */
public class PatrolAndroid extends Enemy {

    private enum MovePattern {
        COMBO_SLASH,
        LEAP_CLEAVE
    }

    private final double patrolMinX;
    private final double patrolMaxX;

    private MovePattern pattern = MovePattern.COMBO_SLASH;
    private int comboStep = 0;
    private int cycleCounter = 0;
    private double backstepCooldown = 0.0;

    private static final double BASE_PATROL_SPEED = 78.0;
    private static final double BASE_CHASE_SPEED = 135.0;
    private static final double CLOSE_RANGE = 84.0;
    private static final double LEAP_MIN_RANGE = 128.0;
    private static final double LEAP_MAX_RANGE = 250.0;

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
        this.backstepCooldown = 0.0;
        this.pattern = MovePattern.COMBO_SLASH;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        if (backstepCooldown > 0.0) backstepCooldown = Math.max(0.0, backstepCooldown - dt);

        if (knockbackLockTimer > 0.0) {
            vx *= 0.88;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            return;
        }

        double aggroRange = 350.0 + difficulty.getAiTier() * 34.0;
        double dx = player.getCenterX() - getCenterX();
        double dy = Math.abs(player.getCenterY() - getCenterY());
        double absDx = Math.abs(dx);
        boolean playerVisible = player.isAlive() && absDx <= aggroRange && dy <= 135.0;

        int maxComboHits = (difficulty.getAiTier() >= 3) ? 3 : 2;

        switch (aiState) {
            case PATROL:
                vx = facingRight ? scaledMoveSpeed(BASE_PATROL_SPEED) : -scaledMoveSpeed(BASE_PATROL_SPEED);
                double probeX = facingRight ? (x + width + 6) : (x - 6);
                if (x <= patrolMinX) {
                    facingRight = true;
                } else if (x + width >= patrolMaxX) {
                    facingRight = false;
                } else if (grounded && !hasFloorAhead(probeX, platforms)) {
                    facingRight = !facingRight;
                }

                if (playerVisible) {
                    enterState(AIState.CHASE, 0.22);
                }
                break;

            case CHASE:
                if (!playerVisible) {
                    enterState(AIState.PATROL, 0.0);
                    break;
                }
                facingRight = dx >= 0.0;
                stateTimer = Math.max(0.0, stateTimer - dt);

                // Very Hard+: Reaksi backstep cepat lalu langsung Leap Cleave bila pemain mengayun dekat
                if (difficulty.getAiTier() >= 4 && grounded && backstepCooldown <= 0.0
                        && absDx <= 110.0 && player.getActiveMeleeHitbox() != null) {
                    double backProbe = facingRight ? (x - 65) : (x + width + 65);
                    if (hasFloorAhead(backProbe, platforms)) {
                        vx = facingRight ? -310.0 : 310.0;
                        vy = -180.0;
                        grounded = false;
                        backstepCooldown = 2.6;
                        pattern = MovePattern.LEAP_CLEAVE;
                        comboStep = 0;
                        enterState(AIState.TELEGRAPH, scaledTelegraph(0.46));
                        break;
                    }
                }

                // Normal+: Heal-Punish (langsung melompat menerjang pemain yang sedang Heal)
                boolean healPunish = difficulty.canPunishHeal() && player.isHealing() && grounded
                    && absDx > CLOSE_RANGE && absDx <= LEAP_MAX_RANGE + 55.0;

                if (absDx <= CLOSE_RANGE) {
                    vx = 0.0;
                    pattern = MovePattern.COMBO_SLASH;
                    comboStep = 0;
                    enterState(AIState.TELEGRAPH, scaledTelegraph(0.58));
                } else if (grounded && (healPunish || (stateTimer <= 0.0 && absDx >= LEAP_MIN_RANGE && absDx <= LEAP_MAX_RANGE
                        && (difficulty.getAiTier() >= 2 || cycleCounter % 2 == 1)))) {
                    double jumpProbe = facingRight ? (x + width + 90) : (x - 90);
                    if (hasFloorAhead(jumpProbe, platforms)) {
                        vx = 0.0;
                        pattern = MovePattern.LEAP_CLEAVE;
                        comboStep = 0;
                        enterState(AIState.TELEGRAPH, scaledTelegraph(0.62));
                    } else {
                        moveChase(platforms);
                    }
                } else {
                    moveChase(platforms);
                }
                break;

            case TELEGRAPH:
                vx *= 0.78;
                // Hard+: Mid-combo tracking (berbalik arah mengikuti posisi pemain di tengah kombo!)
                if (difficulty.canTrackMidCombo() && comboStep > 0 && stateTimer > 0.14) {
                    facingRight = dx >= 0.0;
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    beginAttackStep(maxComboHits);
                }
                break;

            case ATTACK:
                if (pattern == MovePattern.COMBO_SLASH) {
                    vx *= 0.88;
                }
                stateTimer -= dt;
                updateSlashHitbox();
                if (stateTimer <= 0.0) {
                    if (pattern == MovePattern.COMBO_SLASH && comboStep + 1 < maxComboHits) {
                        comboStep++;
                        vx = 0.0;
                        enterState(AIState.TELEGRAPH, scaledTelegraph(0.34));
                    } else {
                        vx = 0.0;
                        cycleCounter++;
                        enterState(AIState.RECOVERY, scaledRecovery(0.96));
                    }
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    enterState(playerVisible ? AIState.CHASE : AIState.PATROL, scaledRecovery(0.38));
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
            double speed = scaledMoveSpeed(BASE_CHASE_SPEED);
            vx = facingRight ? speed : -speed;
        }
    }

    private void beginAttackStep(int maxComboHits) {
        playerHitThisAttack = false;
        double lungeScale = 1.0 + difficulty.getAiTier() * 0.06;

        if (pattern == MovePattern.LEAP_CLEAVE) {
            vx = (facingRight ? 245.0 : -245.0) * lungeScale;
            vy = -315.0;
            grounded = false;
            activeAttackDamage = scaledDamage(14);
            activeAttackKnockback = facingRight ? 235.0 : -235.0;
            enterState(AIState.ATTACK, 0.32);
            if (difficulty.getAiTier() >= 5) {
                firePlasmaSlashWave();
            }
        } else if (comboStep == 0) {
            vx = (facingRight ? 150.0 : -150.0) * lungeScale;
            activeAttackDamage = scaledDamage(11);
            activeAttackKnockback = facingRight ? 160.0 : -160.0;
            enterState(AIState.ATTACK, 0.16);
        } else if (comboStep == 1 && maxComboHits == 3) {
            vx = (facingRight ? 205.0 : -205.0) * lungeScale;
            activeAttackDamage = scaledDamage(13);
            activeAttackKnockback = facingRight ? 200.0 : -200.0;
            enterState(AIState.ATTACK, 0.17);
        } else {
            vx = (facingRight ? 255.0 : -255.0) * lungeScale;
            activeAttackDamage = scaledDamage(15);
            activeAttackKnockback = facingRight ? 260.0 : -260.0;
            enterState(AIState.ATTACK, 0.19);
            // Very Hard / Extreme: tebasan penutup melepaskan gelombang plasma jarak menengah
            if (difficulty.getAiTier() >= 4) {
                firePlasmaSlashWave();
            }
        }
        updateSlashHitbox();
    }

    private void firePlasmaSlashWave() {
        double bx = facingRight ? (x + width + 4) : (x - 20);
        double speed = scaledProjSpeed(340.0) * (facingRight ? 1.0 : -1.0);
        spawnProjectile(Projectile.createEnemyBolt(
            bx, y + 20, speed, 0.0, scaledDamage(11), new Color(248, 113, 113)
        ));
    }

    private void updateSlashHitbox() {
        double reachW = (pattern == MovePattern.LEAP_CLEAVE || comboStep >= 1) ? 60.0 : 50.0;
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
            g2.setColor(comboStep >= 2 ? new Color(239, 68, 68)
                      : (pattern == MovePattern.LEAP_CLEAVE ? new Color(249, 115, 22) : new Color(250, 204, 21)));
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