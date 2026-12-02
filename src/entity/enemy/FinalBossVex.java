package entity.enemy;

import core.Camera;
import core.SoundManager;
import core.SoundManager.Sfx;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Final Boss (Sektor 4): KOMANDAN VEX — MECH SOVEREIGN (760 HP, 2 Fase Kompleks & Taktis)
 * Fase 1: 2-Hit Titan Combo, Staggered Dual Volley, Core Slam + Arcing Mortars.
 * Fase 2 (OVERDRIVE): Sweeping Crimson Laser (1,0s telegraph), Overdrive Dash + Reverse Cleave Combo, Orbital Crossfire.
 */
public class FinalBossVex extends Boss {

    private enum AttackPattern {
        NONE,
        TITAN_COMBO,
        STAGGERED_VOLLEY,
        CORE_MORTAR_SLAM,
        SWEEPING_LASER,
        OVERDRIVE_COMBO,
        ORBITAL_CROSSFIRE
    }

    private final double floorY;
    private AttackPattern currentPattern = AttackPattern.NONE;
    private int patternCounter = 0;
    private int comboStep = 0;

    private boolean phaseTwoActivated = false;
    private boolean phaseTransitioning = false;
    private double transitionTimer = 0.0;

    private double subWaveTimer = 0.0;
    private boolean subWavePending = false;

    private double aimDirX = -1.0;
    private double aimDirY = 0.0;
    private double sweepLaserY;
    private double mechPulse = 0.0;

    private static final double CHASE_SPEED_P1 = 132.0;
    private static final double CHASE_SPEED_P2 = 165.0;
    private static final double OVERDRIVE_DASH_SPEED = 580.0;

    public FinalBossVex(double x, double floorY, double arenaMinX, double arenaMaxX) {
        super(
            "KOMANDAN VEX  //  MECH SOVEREIGN",
            x, floorY - 106.0, 76.0, 106.0,
            760, 500,
            arenaMinX, arenaMaxX, 99999.0
        );
        this.floorY = floorY;
        this.sweepLaserY = floorY - 56.0;
    }

    @Override
    public String getEnemyName() { return "KOMANDAN VEX"; }

    @Override
    public int getPhase() { return phaseTwoActivated ? 2 : 1; }

    public boolean isPhaseTransitioning() { return phaseTransitioning; }

    @Override
    protected void onBossReset() {
        currentPattern = AttackPattern.NONE;
        patternCounter = 0;
        comboStep = 0;
        phaseTwoActivated = false;
        phaseTransitioning = false;
        transitionTimer = 0.0;
        subWavePending = false;
        subWaveTimer = 0.0;
    }

    @Override
    public void takeDamage(int amount, double knockbackX) {
        if (!engaged || permanentlyDefeated || phaseTransitioning) {
            return;
        }
        super.takeDamage(amount, knockbackX);

        if (!phaseTwoActivated && isAlive() && hp <= maxHp / 2) {
            phaseTwoActivated = true;
            phaseTransitioning = true;
            transitionTimer = 1.35;
            activeAttackHitbox = null;
            currentPattern = AttackPattern.NONE;
            subWavePending = false;
            comboStep = 0;
            vx = 0.0;
            vy = 0.0;
            requestCameraShake(9.5, 0.50);
            SoundManager.getInstance().play(Sfx.BOSS_PHASE2);
        }
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        mechPulse += dt * (phaseTwoActivated ? 8.0 : 4.0);

        if (!engaged) {
            vx = 0.0;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            clampArena();
            return;
        }

        if (phaseTransitioning) {
            vx = 0.0;
            transitionTimer -= dt;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            clampArena();
            if (transitionTimer <= 0.0) {
                phaseTransitioning = false;
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 44, floorY, false, 16));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 16));
                requestCameraShake(8.0, 0.25);
                enterState(AIState.CHASE, 0.55);
            }
            return;
        }

        // Gelombang proyektil susulan berirama untuk Staggered Volley & Orbital Crossfire
        if (subWavePending) {
            subWaveTimer -= dt;
            if (subWaveTimer <= 0.0) {
                subWavePending = false;
                if (currentPattern == AttackPattern.STAGGERED_VOLLEY) {
                    fireSpreadBolts(new double[] { -0.14, 0.14 }, 390.0, 14, new Color(239, 68, 68));
                } else if (currentPattern == AttackPattern.ORBITAL_CROSSFIRE) {
                    spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 44, floorY, false, 15));
                    spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 15));
                }
            }
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - (y + 38.0);
        double absDx = Math.abs(dx);
        double dist = Math.max(1.0, Math.hypot(dx, dy));

        switch (aiState) {
            case PATROL:
                enterState(AIState.CHASE, 0.45);
                break;

            case CHASE:
                facingRight = dx >= 0.0;
                stateTimer = Math.max(0.0, stateTimer - dt);

                if (!phaseTwoActivated) {
                    updatePhase1Decision(absDx, dx, dy, dist);
                } else {
                    updatePhase2Decision(absDx, dx, dy, dist);
                }
                break;

            case TELEGRAPH:
                vx *= 0.78;
                if ((currentPattern == AttackPattern.STAGGERED_VOLLEY || currentPattern == AttackPattern.ORBITAL_CROSSFIRE)
                        && stateTimer > 0.30) {
                    facingRight = dx >= 0.0;
                    aimDirX = dx / dist;
                    aimDirY = dy / dist;
                } else if (currentPattern == AttackPattern.SWEEPING_LASER && stateTimer > 0.55) {
                    facingRight = dx >= 0.0;
                } else if (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 1 && stateTimer > 0.24) {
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
                    if ((currentPattern == AttackPattern.TITAN_COMBO || currentPattern == AttackPattern.OVERDRIVE_COMBO)
                            && comboStep == 0) {
                        comboStep = 1;
                        vx = 0.0;
                        enterState(AIState.TELEGRAPH, 0.40);
                    } else {
                        vx = 0.0;
                        enterState(AIState.RECOVERY, computeRecoveryDuration());
                    }
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    currentPattern = AttackPattern.NONE;
                    comboStep = 0;
                    enterState(AIState.CHASE, phaseTwoActivated ? 0.48 : 0.62);
                }
                break;
        }

        resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
        clampArena();
        if (aiState == AIState.ATTACK) {
            syncAttackHitbox();
        }
    }

    private void updatePhase1Decision(double absDx, double dx, double dy, double dist) {
        if (absDx <= 145.0) {
            vx = 0.0;
            comboStep = 0;
            currentPattern = (patternCounter % 3 == 2)
                ? AttackPattern.CORE_MORTAR_SLAM
                : AttackPattern.TITAN_COMBO;
            patternCounter++;
            double tele = (currentPattern == AttackPattern.CORE_MORTAR_SLAM) ? 0.78 : 0.68;
            enterState(AIState.TELEGRAPH, tele);
        } else if (absDx <= 580.0 && stateTimer <= 0.0) {
            vx = 0.0;
            comboStep = 0;
            currentPattern = (patternCounter % 2 == 0)
                ? AttackPattern.STAGGERED_VOLLEY
                : AttackPattern.CORE_MORTAR_SLAM;
            patternCounter++;
            aimDirX = dx / dist;
            aimDirY = dy / dist;
            double tele = (currentPattern == AttackPattern.STAGGERED_VOLLEY) ? 0.68 : 0.76;
            enterState(AIState.TELEGRAPH, tele);
        } else {
            vx = facingRight ? CHASE_SPEED_P1 : -CHASE_SPEED_P1;
        }
    }

    private void updatePhase2Decision(double absDx, double dx, double dy, double dist) {
        if (absDx <= 155.0 && stateTimer <= 0.0) {
            vx = 0.0;
            comboStep = 0;
            currentPattern = (patternCounter % 3 == 0)
                ? AttackPattern.TITAN_COMBO
                : AttackPattern.OVERDRIVE_COMBO;
            patternCounter++;
            double tele = (currentPattern == AttackPattern.TITAN_COMBO) ? 0.60 : 0.68;
            enterState(AIState.TELEGRAPH, tele);
        } else if (stateTimer <= 0.0) {
            vx = 0.0;
            comboStep = 0;
            int cycle = patternCounter % 3;
            patternCounter++;
            if (cycle == 0) {
                currentPattern = AttackPattern.SWEEPING_LASER;
                sweepLaserY = floorY - 56.0;
                enterState(AIState.TELEGRAPH, 1.00);
            } else if (cycle == 1) {
                currentPattern = AttackPattern.OVERDRIVE_COMBO;
                enterState(AIState.TELEGRAPH, 0.70);
            } else {
                currentPattern = AttackPattern.ORBITAL_CROSSFIRE;
                aimDirX = dx / dist;
                aimDirY = dy / dist;
                enterState(AIState.TELEGRAPH, 0.74);
            }
        } else {
            vx = facingRight ? CHASE_SPEED_P2 : -CHASE_SPEED_P2;
        }
    }

    private void beginPatternAttack() {
        playerHitThisAttack = false;

        switch (currentPattern) {
            case TITAN_COMBO:
                if (comboStep == 0) {
                    vx = facingRight ? 210.0 : -210.0;
                    activeAttackDamage = 17;
                    activeAttackKnockback = facingRight ? 280.0 : -280.0;
                    enterState(AIState.ATTACK, 0.20);
                } else {
                    vx = facingRight ? 280.0 : -280.0;
                    activeAttackDamage = 21;
                    activeAttackKnockback = facingRight ? 340.0 : -340.0;
                    enterState(AIState.ATTACK, 0.22);
                }
                requestCameraShake(4.8, 0.14);
                break;

            case STAGGERED_VOLLEY:
                fireSpreadBolts(new double[] { -0.28, 0.0, 0.28 }, 390.0, 14, new Color(239, 68, 68));
                subWavePending = true;
                subWaveTimer = 0.36;
                enterState(AIState.ATTACK, 0.44);
                requestCameraShake(3.0, 0.10);
                break;

            case CORE_MORTAR_SLAM:
                vx = 0.0;
                activeAttackDamage = 19;
                activeAttackKnockback = facingRight ? 300.0 : -300.0;
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 44, floorY, false, 16));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 16));
                spawnProjectile(Projectile.createArcingMortar(getCenterX() - 9, y + 18, -260.0, -540.0, 14, new Color(251, 146, 60)));
                spawnProjectile(Projectile.createArcingMortar(getCenterX() - 9, y + 18, 260.0, -540.0, 14, new Color(251, 146, 60)));
                enterState(AIState.ATTACK, 0.24);
                requestCameraShake(7.5, 0.22);
                break;

            case SWEEPING_LASER: {
                vx = 0.0;
                double laserX = facingRight ? (x + width - 4) : arenaMinX;
                double laserW = facingRight
                    ? Math.max(120.0, arenaMaxX - (x + width - 4))
                    : Math.max(120.0, (x + 4) - arenaMinX);
                spawnProjectile(Projectile.createSweepingLaser(
                    laserX, sweepLaserY - 14.0, laserW, 28.0, facingRight, 22
                ));
                enterState(AIState.ATTACK, 0.36);
                requestCameraShake(8.5, 0.28);
                break;
            }

            case OVERDRIVE_COMBO:
                if (comboStep == 0) {
                    vx = facingRight ? OVERDRIVE_DASH_SPEED : -OVERDRIVE_DASH_SPEED;
                    activeAttackDamage = 18;
                    activeAttackKnockback = facingRight ? 340.0 : -340.0;
                    enterState(AIState.ATTACK, 0.46);
                    requestCameraShake(5.5, 0.16);
                } else {
                    // Tebasan balik setelah berhenti dari dash
                    vx = facingRight ? 240.0 : -240.0;
                    activeAttackDamage = 22;
                    activeAttackKnockback = facingRight ? 360.0 : -360.0;
                    enterState(AIState.ATTACK, 0.22);
                    requestCameraShake(6.0, 0.16);
                }
                break;

            case ORBITAL_CROSSFIRE:
                fireSpreadBolts(new double[] { -0.38, -0.13, 0.13, 0.38 }, 380.0, 14, new Color(251, 146, 60));
                spawnProjectile(Projectile.createArcingMortar(getCenterX() - 9, y + 18, -320.0, -560.0, 14, new Color(251, 146, 60)));
                spawnProjectile(Projectile.createArcingMortar(getCenterX() - 9, y + 18, 320.0, -560.0, 14, new Color(251, 146, 60)));
                subWavePending = true;
                subWaveTimer = 0.44;
                enterState(AIState.ATTACK, 0.50);
                requestCameraShake(6.0, 0.18);
                break;

            default:
                enterState(AIState.RECOVERY, 0.85);
                break;
        }
        syncAttackHitbox();
    }

    private void fireSpreadBolts(double[] spread, double speed, int dmg, Color glow) {
        double baseA = Math.atan2(aimDirY, aimDirX);
        for (double off : spread) {
            double a = baseA + off;
            spawnProjectile(Projectile.createEnemyBolt(
                getCenterX() - 8, y + 34,
                Math.cos(a) * speed, Math.sin(a) * speed,
                dmg, glow
            ));
        }
    }

    private void updatePatternAttack(double dt) {
        if (currentPattern == AttackPattern.TITAN_COMBO
                || (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 1)) {
            vx *= Math.pow(0.08, dt);
        } else if (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 0) {
            vx = facingRight ? OVERDRIVE_DASH_SPEED : -OVERDRIVE_DASH_SPEED;
            if ((facingRight && x + width >= arenaMaxX - 6) || (!facingRight && x <= arenaMinX + 6)) {
                stateTimer = 0.0;
                requestCameraShake(7.0, 0.18);
            }
        }
    }

    private double computeRecoveryDuration() {
        switch (currentPattern) {
            case SWEEPING_LASER: return 1.25;
            case OVERDRIVE_COMBO: return 1.22;
            case ORBITAL_CROSSFIRE: return 1.15;
            case CORE_MORTAR_SLAM: return 1.05;
            case TITAN_COMBO: return phaseTwoActivated ? 0.92 : 1.02;
            default: return 0.98;
        }
    }

    private void syncAttackHitbox() {
        if (currentPattern == AttackPattern.TITAN_COMBO
                || (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 1)) {
            double rw = comboStep == 1 ? 108.0 : 94.0;
            double rh = 72.0;
            double hx = facingRight ? (x + width - 8) : (x - rw + 8);
            activeAttackHitbox = new Rectangle2D.Double(hx, y + 18, rw, rh);
        } else if (currentPattern == AttackPattern.CORE_MORTAR_SLAM) {
            activeAttackHitbox = new Rectangle2D.Double(x - 42, y + height - 46, width + 84, 46);
        } else if (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 0) {
            activeAttackHitbox = new Rectangle2D.Double(x - 8, y + 26, width + 16, height - 26);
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
        if (!isAlive() || !camera.isVisible(new Rectangle2D.Double(x - 1200, y - 60, width + 2400, height + 100))) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        double pulse = 0.5 + 0.5 * Math.sin(mechPulse);

        if (phaseTransitioning) {
            int ring = (int) (18 + 26 * (1.0 - transitionTimer / 1.35));
            g2.setColor(new Color(239, 68, 68, 95));
            g2.fillRect(sx - ring, sy - ring, sw + ring * 2, sh + ring * 2);
            g2.setColor(new Color(250, 204, 21, 210));
            g2.drawRect(sx - ring, sy - ring, sw + ring * 2, sh + ring * 2);

            g2.setFont(new Font("Consolas", Font.BOLD, 16));
            g2.setColor(new Color(250, 204, 21));
            g2.drawString("OVERDRIVE ENGAGED!", sx - 42, sy - 24);
        }

        if (aiState == AIState.TELEGRAPH) {
            if (currentPattern == AttackPattern.SWEEPING_LASER) {
                int lx = camera.worldToScreenX(facingRight ? (x + width - 4) : arenaMinX);
                int lw = (int) Math.round(facingRight
                    ? Math.max(120.0, arenaMaxX - (x + width - 4))
                    : Math.max(120.0, (x + 4) - arenaMinX));
                int ly = camera.worldToScreenY(sweepLaserY);
                g2.setColor(new Color(239, 68, 68, (int) (80 + 95 * pulse)));
                g2.fillRect(lx, ly - 10, lw, 20);
                g2.setColor(new Color(250, 204, 21));
                g2.fillRect(lx, ly - 2, lw, 4);
            } else if (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 0) {
                g2.setColor(new Color(239, 68, 68, 125));
                int lx = facingRight ? (sx + sw) : (sx - 340);
                g2.fillRect(lx, sy + sh / 2 - 5, 340, 10);
                g2.setColor(new Color(250, 204, 21));
                g2.drawRect(lx, sy + sh / 2 - 5, 340, 10);
            } else if (currentPattern == AttackPattern.TITAN_COMBO
                    || (currentPattern == AttackPattern.OVERDRIVE_COMBO && comboStep == 1)) {
                g2.setColor(comboStep == 1 ? new Color(249, 115, 22) : new Color(250, 204, 21));
                int wx = facingRight ? (sx - 10) : (sx + sw - 6);
                g2.fillRect(wx, sy - 26, 16, 56);
                g2.setColor(new Color(254, 249, 195));
                g2.fillRect(wx + 4, sy - 22, 8, 48);
            } else if (currentPattern == AttackPattern.CORE_MORTAR_SLAM) {
                g2.setColor(new Color(239, 68, 68, 130));
                g2.fillRect(sx - 64, sy + sh - 10, sw + 128, 10);
                g2.setColor(new Color(250, 204, 21));
                g2.fillRect(sx - 44, sy + sh - 14, sw + 88, 4);
            } else if (currentPattern == AttackPattern.STAGGERED_VOLLEY || currentPattern == AttackPattern.ORBITAL_CROSSFIRE) {
                int cx = sx + sw / 2;
                int cy = sy + 36;
                double baseA = Math.atan2(aimDirY, aimDirX);
                double[] lines = (currentPattern == AttackPattern.ORBITAL_CROSSFIRE)
                    ? new double[] { -0.38, -0.13, 0.13, 0.38 }
                    : new double[] { -0.28, 0.0, 0.28 };
                g2.setColor(new Color(250, 204, 21, 155));
                for (double off : lines) {
                    double a = baseA + off;
                    g2.drawLine(cx, cy, (int) (cx + Math.cos(a) * 260), (int) (cy + Math.sin(a) * 260));
                }
            }
        }

        if (phaseTwoActivated && !phaseTransitioning) {
            g2.setColor(new Color(220, 38, 38, (int) (35 + 35 * pulse)));
            g2.fillRect(sx - 12, sy - 8, sw + 24, sh + 10);
        }

        g2.setColor(new Color(18, 18, 28));
        g2.fillRect(sx + 6, sy + sh - 24, 22, 24);
        g2.fillRect(sx + sw - 28, sy + sh - 24, 22, 24);
        g2.setColor(phaseTwoActivated ? new Color(250, 204, 21) : new Color(239, 68, 68));
        g2.fillRect(sx + 10, sy + sh - 18, 14, 4);
        g2.fillRect(sx + sw - 24, sy + sh - 18, 14, 4);

        Color hull = !engaged ? new Color(48, 36, 52)
                   : (aiState == AIState.RECOVERY ? new Color(82, 36, 52)
                   : (phaseTwoActivated ? new Color(153, 27, 27) : new Color(98, 22, 42)));
        g2.setColor(hull);
        g2.fillRect(sx + 2, sy + 20, sw - 4, sh - 42);
        g2.setColor(new Color(20, 14, 26));
        g2.fillRect(sx + 14, sy + 30, sw - 28, 34);

        g2.setColor(new Color(51, 58, 74));
        g2.fillRect(sx - 10, sy + 16, 18, 30);
        g2.fillRect(sx + sw - 8, sy + 16, 18, 30);
        g2.setColor(new Color(250, 204, 21));
        g2.fillRect(sx - 10, sy + 16, 18, 5);
        g2.fillRect(sx + sw - 8, sy + 16, 18, 5);

        Color coreColor = phaseTwoActivated
            ? new Color(250, 204, 21, (int) (190 + 65 * pulse))
            : new Color(239, 68, 68, (int) (185 + 70 * pulse));
        g2.setColor(coreColor);
        g2.fillRect(sx + sw / 2 - 11, sy + 38, 22, 18);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx + sw / 2 - 5, sy + 43, 10, 8);

        g2.setColor(new Color(34, 22, 38));
        g2.fillRect(sx + 14, sy + 2, sw - 28, 20);
        g2.setColor(new Color(250, 204, 21));
        g2.fillRect(sx + 16, sy - 6, 6, 10);
        g2.fillRect(sx + sw - 22, sy - 6, 6, 10);

        g2.setColor(phaseTwoActivated ? new Color(250, 204, 21) : new Color(239, 68, 68));
        int visorX = facingRight ? (sx + sw - 32) : (sx + 16);
        g2.fillRect(visorX, sy + 8, 16, 6);

        if (aiState == AIState.ATTACK && activeAttackHitbox != null) {
            int ax = camera.worldToScreenX(activeAttackHitbox.x);
            int ay = camera.worldToScreenY(activeAttackHitbox.y);
            int aw = (int) Math.round(activeAttackHitbox.width);
            int ah = (int) Math.round(activeAttackHitbox.height);
            g2.setColor(new Color(239, 68, 68, 130));
            g2.fillRect(ax, ay, aw, ah);
            g2.setColor(new Color(254, 240, 138));
            g2.drawRect(ax, ay, aw - 1, ah - 1);
        }

        if (hitFlashTimer > 0.0) {
            int alpha = (int) Math.round(235 * (hitFlashTimer / HIT_FLASH_DURATION));
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, alpha))));
            g2.fillRect(sx + 14, sy + 2, sw - 28, 20);
            g2.fillRect(sx - 10, sy + 16, sw + 20, 30);
            g2.fillRect(sx + 2, sy + 20, sw - 4, sh - 42);
            g2.fillRect(sx + 6, sy + sh - 24, 22, 24);
            g2.fillRect(sx + sw - 28, sy + sh - 24, 22, 24);
        }

        renderHealthBarAndTelegraph(g2, camera);
    }
}