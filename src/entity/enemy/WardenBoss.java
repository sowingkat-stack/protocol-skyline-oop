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
 * Mini-Boss 1 (Sektor 2): WARDEN-02 // HEAVY AEGIS UNIT
 * 3 Pola Serangan Soulslike: Plasma Cleave, Seismic Slam (Shockwave), dan Aegis Bull Charge.
 */
public class WardenBoss extends Boss {

    private enum AttackPattern {
        NONE,
        PLASMA_CLEAVE,
        SEISMIC_SLAM,
        BULL_CHARGE
    }

    private final double floorY;
    private AttackPattern currentPattern = AttackPattern.NONE;
    private int patternCounter = 0;
    private boolean slamShockwaveFired = false;
    private double idlePulse = 0.0;

    private static final double CHASE_SPEED = 148.0;
    private static final double CHARGE_SPEED = 610.0;

    public WardenBoss(double x, double floorY, double arenaMinX, double arenaMaxX, double triggerX) {
        super(
            "WARDEN-02  //  HEAVY AEGIS UNIT",
            x, floorY - 86.0, 64.0, 86.0,
            360, 150,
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
        slamShockwaveFired = false;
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

        double speedScale = (getPhase() == 2) ? 0.84 : 1.0;
        double dx = player.getCenterX() - getCenterX();
        double absDx = Math.abs(dx);

        switch (aiState) {
            case PATROL:
                enterState(AIState.CHASE, 0.0);
                break;

            case CHASE:
                facingRight = dx >= 0.0;
                if (absDx <= 118.0) {
                    vx = 0.0;
                    // Di jarak dekat: dominan Cleave, sesekali Seismic Slam
                    currentPattern = (patternCounter % 3 == 2)
                        ? AttackPattern.SEISMIC_SLAM
                        : AttackPattern.PLASMA_CLEAVE;
                    patternCounter++;
                    double teleTime = (currentPattern == AttackPattern.SEISMIC_SLAM ? 0.66 : 0.56) * speedScale;
                    enterState(AIState.TELEGRAPH, teleTime);
                } else if (absDx <= 430.0 && stateTimer <= 0.0) {
                    vx = 0.0;
                    // Di jarak menengah/jauh: bergantian Bull Charge & Seismic Slam
                    currentPattern = (patternCounter % 2 == 0)
                        ? AttackPattern.BULL_CHARGE
                        : AttackPattern.SEISMIC_SLAM;
                    patternCounter++;
                    double teleTime = (currentPattern == AttackPattern.BULL_CHARGE ? 0.60 : 0.64) * speedScale;
                    enterState(AIState.TELEGRAPH, teleTime);
                } else {
                    vx = facingRight ? CHASE_SPEED : -CHASE_SPEED;
                    stateTimer = Math.max(0.0, stateTimer - dt);
                }
                break;

            case TELEGRAPH:
                vx *= 0.75;
                if (currentPattern == AttackPattern.SEISMIC_SLAM && stateTimer > 0.35) {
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
                    vx = 0.0;
                    double rec = (currentPattern == AttackPattern.BULL_CHARGE ? 0.92
                               : (currentPattern == AttackPattern.SEISMIC_SLAM ? 0.86 : 0.74)) * speedScale;
                    enterState(AIState.RECOVERY, rec);
                }
                break;

            case RECOVERY:
                vx *= 0.78;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    currentPattern = AttackPattern.NONE;
                    // Jeda singkat 0.35s di CHASE sebelum boleh memicu ranged/charge lagi
                    enterState(AIState.CHASE, 0.35);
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
        slamShockwaveFired = false;

        switch (currentPattern) {
            case PLASMA_CLEAVE:
                vx = facingRight ? 270.0 : -270.0;
                activeAttackDamage = 30;
                activeAttackKnockback = facingRight ? 360.0 : -360.0;
                enterState(AIState.ATTACK, 0.22);
                requestCameraShake(4.0, 0.12);
                break;

            case SEISMIC_SLAM:
                vx = 0.0;
                activeAttackDamage = 26;
                activeAttackKnockback = facingRight ? 320.0 : -320.0;
                enterState(AIState.ATTACK, 0.24);
                // Luncurkan 2 Floor Shockwave ke kiri & kanan arena
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 48, floorY, false, 24));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 24));
                slamShockwaveFired = true;
                requestCameraShake(8.0, 0.24);
                break;

            case BULL_CHARGE:
                vx = facingRight ? CHARGE_SPEED : -CHARGE_SPEED;
                activeAttackDamage = 28;
                activeAttackKnockback = facingRight ? 400.0 : -400.0;
                enterState(AIState.ATTACK, 0.48);
                requestCameraShake(4.5, 0.16);
                break;

            default:
                enterState(AIState.RECOVERY, 0.5);
                break;
        }
        syncAttackHitbox();
    }

    private void updatePatternAttack(double dt) {
        if (currentPattern == AttackPattern.PLASMA_CLEAVE) {
            vx *= Math.pow(0.08, dt);
        } else if (currentPattern == AttackPattern.BULL_CHARGE) {
            vx = facingRight ? CHARGE_SPEED : -CHARGE_SPEED;
            // Berhenti jika menabrak ujung arena
            if ((facingRight && x + width >= arenaMaxX - 4) || (!facingRight && x <= arenaMinX + 4)) {
                stateTimer = 0.0;
                requestCameraShake(6.5, 0.18);
            }
        }
    }

    private void syncAttackHitbox() {
        if (currentPattern == AttackPattern.PLASMA_CLEAVE) {
            double rw = 86.0;
            double rh = 64.0;
            double hx = facingRight ? (x + width - 8) : (x - rw + 8);
            activeAttackHitbox = new Rectangle2D.Double(hx, y + 10, rw, rh);
        } else if (currentPattern == AttackPattern.SEISMIC_SLAM) {
            activeAttackHitbox = new Rectangle2D.Double(x - 36, y + height - 44, width + 72, 44);
        } else if (currentPattern == AttackPattern.BULL_CHARGE) {
            activeAttackHitbox = new Rectangle2D.Double(x - 8, y + 8, width + 16, height - 10);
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

        // Telegraph visual khusus per pola serangan
        if (aiState == AIState.TELEGRAPH) {
            if (currentPattern == AttackPattern.BULL_CHARGE) {
                g2.setColor(new Color(239, 68, 68, 120));
                int lx = facingRight ? (sx + sw) : (sx - 260);
                g2.fillRect(lx, sy + sh / 2 - 4, 260, 8);
                g2.setColor(new Color(250, 204, 21));
                g2.drawRect(lx, sy + sh / 2 - 4, 260, 8);
            } else if (currentPattern == AttackPattern.SEISMIC_SLAM) {
                g2.setColor(new Color(239, 68, 68, 130));
                g2.fillRect(sx - 56, sy + sh - 8, sw + 112, 8);
                g2.setColor(new Color(250, 204, 21));
                g2.fillRect(sx - 36, sy + sh - 12, sw + 72, 4);
            } else if (currentPattern == AttackPattern.PLASMA_CLEAVE) {
                g2.setColor(new Color(250, 204, 21));
                int wx = facingRight ? (sx - 8) : (sx + sw - 6);
                g2.fillRect(wx, sy - 22, 14, 48);
                g2.setColor(new Color(254, 249, 195));
                g2.fillRect(wx + 4, sy - 18, 6, 40);
            }
        }

        // Kaki baja berat
        g2.setColor(new Color(18, 22, 34));
        g2.fillRect(sx + 6, sy + sh - 20, 18, 20);
        g2.fillRect(sx + sw - 24, sy + sh - 20, 18, 20);

        // Badan armor besar WARDEN-02
        Color armorMain = !engaged ? new Color(51, 58, 74)
                        : (aiState == AIState.RECOVERY ? new Color(82, 44, 58)
                        : (overdrive ? new Color(153, 27, 27) : new Color(120, 32, 42)));
        g2.setColor(armorMain);
        g2.fillRect(sx + 2, sy + 18, sw - 4, sh - 36);
        g2.setColor(new Color(24, 18, 28));
        g2.fillRect(sx + 12, sy + 28, sw - 24, 26);

        // Pelindung bahu masif
        g2.setColor(new Color(71, 85, 105));
        g2.fillRect(sx - 6, sy + 16, 14, 24);
        g2.fillRect(sx + sw - 8, sy + 16, 14, 24);

        // Inti reaktor dada (berdenyut merah saat engaged / overdrive)
        double pulse = 0.5 + 0.5 * Math.sin(idlePulse * (overdrive ? 2.2 : 1.0));
        Color coreColor = !engaged ? new Color(100, 116, 139)
                        : (aiState == AIState.TELEGRAPH ? new Color(250, 204, 21)
                        : new Color(239, 68, 68, (int) (185 + 70 * pulse)));
        g2.setColor(coreColor);
        g2.fillRect(sx + sw / 2 - 8, sy + 34, 16, 14);

        // Kepala & Visor berat
        g2.setColor(new Color(40, 30, 44));
        g2.fillRect(sx + 12, sy, sw - 24, 20);
        g2.setColor(engaged ? new Color(248, 113, 113) : new Color(148, 163, 184));
        int visorX = facingRight ? (sx + sw - 28) : (sx + 14);
        g2.fillRect(visorX, sy + 7, 14, 6);

        // Visual serangan aktif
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

        // White Hit-Flash modern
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