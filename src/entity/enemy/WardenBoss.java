package entity.enemy;

import core.Camera;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Mini-Boss 1 (Sektor 2): WARDEN-02 // HEAVY AEGIS UNIT
 * 4 Pola Serangan Taktis (damage lebih rendah, pola lebih bervariasi & terbaca):
 * 1) Double Plasma Cleave (2 ayunan berirama)
 * 2) Seismic Slam (+ gelombang susulan di Fase 2)
 * 3) Aegis Bull Charge (pusing 1,35 dtk bila menabrak dinding arena!)
 * 4) Mortar Arc Barrage (3 bola plasma melambung bergravitasi)
 */
public class WardenBoss extends Boss {

    private enum AttackPattern {
        NONE,
        DOUBLE_CLEAVE,
        SEISMIC_SLAM,
        BULL_CHARGE,
        MORTAR_BARRAGE
    }

    private final double floorY;
    private AttackPattern currentPattern = AttackPattern.NONE;
    private int patternCounter = 0;
    private int comboStep = 0;
    private boolean wallStunned = false;
    private boolean secondShockwavePending = false;
    private double secondShockwaveTimer = 0.0;
    private double idlePulse = 0.0;

    private static final double CHASE_SPEED = 128.0;
    private static final double CHARGE_SPEED = 510.0;

    public WardenBoss(double x, double floorY, double arenaMinX, double arenaMaxX, double triggerX) {
        super(
            "WARDEN-02  //  HEAVY AEGIS UNIT",
            x, floorY - 86.0, 64.0, 86.0,
            460, 180,
            arenaMinX, arenaMaxX, triggerX
        );
        this.floorY = floorY;
    }

    @Override
    public String getEnemyName() { return "WARDEN-02"; }

    @Override
    protected void onBossReset() {
        currentPattern = AttackPattern.NONE;
        patternCounter = 0;
        comboStep = 0;
        wallStunned = false;
        secondShockwavePending = false;
        secondShockwaveTimer = 0.0;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        idlePulse += dt * 4.0;

        if (!engaged) {
            vx = 0.0;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            clampArena();
            return;
        }

        // Gelombang kejut susulan khusus Fase 2 saat Seismic Slam
        if (secondShockwavePending) {
            secondShockwaveTimer -= dt;
            if (secondShockwaveTimer <= 0.0) {
                secondShockwavePending = false;
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 44, floorY, false, 15));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 15));
                requestCameraShake(5.5, 0.16);
            }
        }

        double speedScale = (getPhase() == 2) ? 0.90 : 1.0;
        double dx = player.getCenterX() - getCenterX();
        double absDx = Math.abs(dx);

        switch (aiState) {
            case PATROL:
                enterState(AIState.CHASE, 0.45);
                break;

            case CHASE:
                facingRight = dx >= 0.0;
                stateTimer = Math.max(0.0, stateTimer - dt);

                if (absDx <= 125.0) {
                    vx = 0.0;
                    comboStep = 0;
                    currentPattern = (patternCounter % 3 == 2)
                        ? AttackPattern.SEISMIC_SLAM
                        : AttackPattern.DOUBLE_CLEAVE;
                    patternCounter++;
                    double tele = (currentPattern == AttackPattern.SEISMIC_SLAM ? 0.80 : 0.72) * speedScale;
                    enterState(AIState.TELEGRAPH, tele);
                } else if (absDx <= 500.0 && stateTimer <= 0.0) {
                    vx = 0.0;
                    comboStep = 0;
                    int pick = patternCounter % 3;
                    patternCounter++;
                    if (pick == 0) {
                        currentPattern = AttackPattern.BULL_CHARGE;
                        enterState(AIState.TELEGRAPH, 0.78 * speedScale);
                    } else if (pick == 1) {
                        currentPattern = AttackPattern.MORTAR_BARRAGE;
                        enterState(AIState.TELEGRAPH, 0.70 * speedScale);
                    } else {
                        currentPattern = AttackPattern.SEISMIC_SLAM;
                        enterState(AIState.TELEGRAPH, 0.80 * speedScale);
                    }
                } else {
                    vx = facingRight ? CHASE_SPEED : -CHASE_SPEED;
                }
                break;

            case TELEGRAPH:
                vx *= 0.76;
                if (currentPattern == AttackPattern.SEISMIC_SLAM && stateTimer > 0.42) {
                    facingRight = dx >= 0.0;
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    beginPatternAttack();
                }
                break;

            case ATTACK:
                stateTimer -= dt;
                updatePatternAttack(dt);
                if (stateTimer <= 0.0) {
                    if (currentPattern == AttackPattern.DOUBLE_CLEAVE && comboStep == 0) {
                        // Lanjut ke ayunan kedua (arah terkunci supaya bisa di-dodge ke belakang!)
                        comboStep = 1;
                        vx = 0.0;
                        enterState(AIState.TELEGRAPH, 0.36 * speedScale);
                    } else {
                        vx = 0.0;
                        double rec;
                        if (wallStunned) {
                            rec = 1.40;
                        } else if (currentPattern == AttackPattern.BULL_CHARGE) {
                            rec = 1.10 * speedScale;
                        } else if (currentPattern == AttackPattern.SEISMIC_SLAM) {
                            rec = 1.08 * speedScale;
                        } else {
                            rec = 1.00 * speedScale;
                        }
                        enterState(AIState.RECOVERY, rec);
                    }
                }
                break;

            case RECOVERY:
                vx *= 0.78;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    wallStunned = false;
                    currentPattern = AttackPattern.NONE;
                    enterState(AIState.CHASE, 0.55);
                }
                break;
        }

        resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
        clampArena();
        if (aiState == AIState.ATTACK) {
            syncAttackHitbox();
        }
    }

    private void beginPatternAttack() {
        playerHitThisAttack = false;
        wallStunned = false;

        switch (currentPattern) {
            case DOUBLE_CLEAVE:
                if (comboStep == 0) {
                    vx = facingRight ? 185.0 : -185.0;
                    activeAttackDamage = 15;
                    activeAttackKnockback = facingRight ? 260.0 : -260.0;
                    enterState(AIState.ATTACK, 0.20);
                } else {
                    vx = facingRight ? 260.0 : -260.0;
                    activeAttackDamage = 19;
                    activeAttackKnockback = facingRight ? 340.0 : -340.0;
                    enterState(AIState.ATTACK, 0.22);
                }
                requestCameraShake(4.0, 0.12);
                break;

            case SEISMIC_SLAM:
                vx = 0.0;
                activeAttackDamage = 18;
                activeAttackKnockback = facingRight ? 280.0 : -280.0;
                enterState(AIState.ATTACK, 0.24);
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 44, floorY, false, 16));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 16));
                if (getPhase() == 2) {
                    secondShockwavePending = true;
                    secondShockwaveTimer = 0.52;
                }
                requestCameraShake(7.5, 0.24);
                break;

            case BULL_CHARGE:
                vx = facingRight ? CHARGE_SPEED : -CHARGE_SPEED;
                activeAttackDamage = 20;
                activeAttackKnockback = facingRight ? 340.0 : -340.0;
                enterState(AIState.ATTACK, 0.56);
                requestCameraShake(4.5, 0.16);
                break;

            case MORTAR_BARRAGE: {
                vx = 0.0;
                double dir = facingRight ? 1.0 : -1.0;
                double[] vxSpeeds = { 160.0 * dir, 290.0 * dir, 420.0 * dir };
                double[] vySpeeds = { -510.0, -560.0, -520.0 };
                for (int i = 0; i < 3; i++) {
                    spawnProjectile(Projectile.createArcingMortar(
                        getCenterX() - 9, y + 14,
                        vxSpeeds[i], vySpeeds[i], 14, new Color(251, 146, 60)
                    ));
                }
                enterState(AIState.ATTACK, 0.20);
                requestCameraShake(4.0, 0.12);
                break;
            }

            default:
                enterState(AIState.RECOVERY, 0.8);
                break;
        }
        syncAttackHitbox();
    }

    private void updatePatternAttack(double dt) {
        if (currentPattern == AttackPattern.DOUBLE_CLEAVE) {
            vx *= Math.pow(0.08, dt);
        } else if (currentPattern == AttackPattern.BULL_CHARGE) {
            vx = facingRight ? CHARGE_SPEED : -CHARGE_SPEED;
            if ((facingRight && x + width >= arenaMaxX - 4) || (!facingRight && x <= arenaMinX + 4)) {
                wallStunned = true;
                stateTimer = 0.0;
                requestCameraShake(8.0, 0.24);
            }
        }
    }

    private void syncAttackHitbox() {
        if (currentPattern == AttackPattern.DOUBLE_CLEAVE) {
            double rw = comboStep == 1 ? 94.0 : 82.0;
            double rh = 62.0;
            double hx = facingRight ? (x + width - 8) : (x - rw + 8);
            activeAttackHitbox = new Rectangle2D.Double(hx, y + 12, rw, rh);
        } else if (currentPattern == AttackPattern.SEISMIC_SLAM) {
            activeAttackHitbox = new Rectangle2D.Double(x - 36, y + height - 42, width + 72, 42);
        } else if (currentPattern == AttackPattern.BULL_CHARGE) {
            activeAttackHitbox = new Rectangle2D.Double(x - 6, y + 20, width + 12, height - 20);
        } else {
            activeAttackHitbox = null;
        }
    }

    private void clampArena() {
        if (x < arenaMinX) {
            x = arenaMinX;
            if (vx < 0) vx = 0;
        }
        if (x + width > arenaMaxX) {
            x = arenaMaxX - width;
            if (vx > 0) vx = 0;
        }
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        if (!isAlive() || !camera.isVisible(new Rectangle2D.Double(x - 100, y - 40, width + 200, height + 60))) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        boolean overdrive = (getPhase() == 2);

        if (aiState == AIState.TELEGRAPH) {
            if (currentPattern == AttackPattern.BULL_CHARGE) {
                g2.setColor(new Color(239, 68, 68, 120));
                int lx = facingRight ? (sx + sw) : (sx - 280);
                g2.fillRect(lx, sy + sh / 2 - 4, 280, 8);
                g2.setColor(new Color(250, 204, 21));
                g2.drawRect(lx, sy + sh / 2 - 4, 280, 8);
            } else if (currentPattern == AttackPattern.SEISMIC_SLAM) {
                g2.setColor(new Color(239, 68, 68, 130));
                g2.fillRect(sx - 56, sy + sh - 8, sw + 112, 8);
                g2.setColor(new Color(250, 204, 21));
                g2.fillRect(sx - 36, sy + sh - 12, sw + 72, 4);
            } else if (currentPattern == AttackPattern.DOUBLE_CLEAVE) {
                g2.setColor(comboStep == 1 ? new Color(249, 115, 22) : new Color(250, 204, 21));
                int wx = facingRight ? (sx - 8) : (sx + sw - 6);
                g2.fillRect(wx, sy - 22, 14, 48);
                g2.setColor(new Color(254, 249, 195));
                g2.fillRect(wx + 4, sy - 18, 6, 40);
            } else if (currentPattern == AttackPattern.MORTAR_BARRAGE) {
                g2.setColor(new Color(251, 146, 60, 170));
                g2.drawOval(sx + sw / 2 - 22, sy - 26, 44, 24);
                g2.setColor(new Color(254, 249, 195));
                g2.fillOval(sx + sw / 2 - 6, sy - 18, 12, 12);
            }
        }

        g2.setColor(new Color(18, 22, 34));
        g2.fillRect(sx + 6, sy + sh - 20, 18, 20);
        g2.fillRect(sx + sw - 24, sy + sh - 20, 18, 20);

        Color armorMain = !engaged ? new Color(51, 58, 74)
                        : (aiState == AIState.RECOVERY ? new Color(82, 44, 58)
                        : (overdrive ? new Color(153, 27, 27) : new Color(120, 32, 42)));
        g2.setColor(armorMain);
        g2.fillRect(sx + 2, sy + 18, sw - 4, sh - 36);
        g2.setColor(new Color(24, 18, 28));
        g2.fillRect(sx + 12, sy + 28, sw - 24, 26);

        g2.setColor(new Color(71, 85, 105));
        g2.fillRect(sx - 6, sy + 16, 14, 24);
        g2.fillRect(sx + sw - 8, sy + 16, 14, 24);

        double pulse = 0.5 + 0.5 * Math.sin(idlePulse * (overdrive ? 2.2 : 1.0));
        Color coreColor = !engaged ? new Color(100, 116, 139)
                        : (aiState == AIState.TELEGRAPH ? new Color(250, 204, 21)
                        : new Color(239, 68, 68, (int) (185 + 70 * pulse)));
        g2.setColor(coreColor);
        g2.fillRect(sx + sw / 2 - 8, sy + 34, 16, 14);

        g2.setColor(new Color(40, 30, 44));
        g2.fillRect(sx + 12, sy, sw - 24, 20);
        g2.setColor(engaged ? new Color(248, 113, 113) : new Color(148, 163, 184));
        int visorX = facingRight ? (sx + sw - 28) : (sx + 14);
        g2.fillRect(visorX, sy + 7, 14, 6);

        if (wallStunned && aiState == AIState.RECOVERY) {
            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            g2.setColor(new Color(250, 204, 21));
            g2.drawString("STUNNED!", sx + 2, sy - 14);
        }

        if (aiState == AIState.ATTACK && activeAttackHitbox != null) {
            int ax = camera.worldToScreenX(activeAttackHitbox.x);
            int ay = camera.worldToScreenY(activeAttackHitbox.y);
            int aw = (int) Math.round(activeAttackHitbox.width);
            int ah = (int) Math.round(activeAttackHitbox.height);
            g2.setColor(new Color(239, 68, 68, 125));
            g2.fillRect(ax, ay, aw, ah);
            g2.setColor(new Color(254, 202, 202));
            g2.drawRect(ax, ay, aw - 1, ah - 1);
        }

        if (hitFlashTimer > 0.0) {
            int alpha = (int) Math.round(235 * (hitFlashTimer / HIT_FLASH_DURATION));
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, alpha))));
            g2.fillRect(sx + 12, sy, sw - 24, 20);
            g2.fillRect(sx - 6, sy + 16, sw + 12, 24);
            g2.fillRect(sx + 2, sy + 18, sw - 4, sh - 36);
            g2.fillRect(sx + 6, sy + sh - 20, 18, 20);
            g2.fillRect(sx + sw - 24, sy + sh - 20, 18, 20);
        }

        renderHealthBarAndTelegraph(g2, camera);
    }
}