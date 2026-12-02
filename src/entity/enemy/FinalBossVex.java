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
 * Final Boss (Sektor 4): KOMANDAN VEX — MECH SOVEREIGN (2 Fase Penuh)
 * Fase 1 (100%-51%): Titan Plasma Cleave, Tri-Plasma Volley, Seismic Core Slam.
 * Fase 2 (<=50% OVERDRIVE): Sweeping Crimson Laser, Overdrive Dash-Cleave, Orbital Barrage + Shockwave.
 */
public class FinalBossVex extends Boss {

    private enum AttackPattern {
        NONE,
        TITAN_CLEAVE,
        PLASMA_VOLLEY,
        CORE_SLAM,
        SWEEPING_LASER,
        OVERDRIVE_DASH,
        ORBITAL_BARRAGE
    }

    private final double floorY;
    private AttackPattern currentPattern = AttackPattern.NONE;
    private int patternCounter = 0;

    private boolean phaseTwoActivated = false;
    private boolean phaseTransitioning = false;
    private double transitionTimer = 0.0;

    private double aimDirX = -1.0;
    private double aimDirY = 0.0;
    private double sweepLaserY;
    private double mechPulse = 0.0;

    private static final double CHASE_SPEED_P1 = 155.0;
    private static final double CHASE_SPEED_P2 = 195.0;
    private static final double OVERDRIVE_DASH_SPEED = 720.0;

    public FinalBossVex(double x, double floorY, double arenaMinX, double arenaMaxX) {
        super(
            "KOMANDAN VEX  //  MECH SOVEREIGN",
            x, floorY - 106.0, 76.0, 106.0,
            600, 500,
            arenaMinX, arenaMaxX, 99999.0 // Dipicu eksplisit lewat FogGate
        );
        this.floorY = floorY;
        this.sweepLaserY = floorY - 56.0;
    }

    @Override
    public String getEnemyName() { return "KOMANDAN VEX"; }

    @Override
    public int getPhase() {
        return phaseTwoActivated ? 2 : 1;
    }

    public boolean isPhaseTransitioning() {
        return phaseTransitioning;
    }

    @Override
    protected void onBossReset() {
        currentPattern = AttackPattern.NONE;
        patternCounter = 0;
        phaseTwoActivated = false;
        phaseTransitioning = false;
        transitionTimer = 0.0;
    }

    @Override
    public void takeDamage(int amount, double knockbackX) {
        if (!engaged || permanentlyDefeated || phaseTransitioning) {
            return;
        }
        super.takeDamage(amount, knockbackX);

        // Pemicu dramatis Transisi Fase 2 tepat saat HP <= 50%
        if (!phaseTwoActivated && isAlive() && hp <= maxHp / 2) {
            phaseTwoActivated = true;
            phaseTransitioning = true;
            transitionTimer = 1.15;
            activeAttackHitbox = null;
            currentPattern = AttackPattern.NONE;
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
        mechPulse += dt * (phaseTwoActivated ? 8.5 : 4.2);

        if (!engaged) {
            vx = 0.0;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            clampArena();
            return;
        }

        // Fase transisi Overdrive (1,15 dtk): kumpulkan energi lalu lepaskan dual shockwave pembuka
        if (phaseTransitioning) {
            vx = 0.0;
            transitionTimer -= dt;
            resolveGroundPhysics(dt, platforms, mapWidth, pitKillY);
            clampArena();
            if (transitionTimer <= 0.0) {
                phaseTransitioning = false;
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 48, floorY, false, 24));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 24));
                requestCameraShake(8.0, 0.25);
                enterState(AIState.CHASE, 0.40);
            }
            return;
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - (y + 38.0);
        double absDx = Math.abs(dx);
        double dist = Math.max(1.0, Math.hypot(dx, dy));

        switch (aiState) {
            case PATROL:
                enterState(AIState.CHASE, 0.25);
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
                if ((currentPattern == AttackPattern.PLASMA_VOLLEY || currentPattern == AttackPattern.ORBITAL_BARRAGE)
                        && stateTimer > 0.22) {
                    facingRight = dx >= 0.0;
                    aimDirX = dx / dist;
                    aimDirY = dy / dist;
                } else if (currentPattern == AttackPattern.SWEEPING_LASER && stateTimer > 0.42) {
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
                    enterState(AIState.RECOVERY, computeRecoveryDuration());
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    currentPattern = AttackPattern.NONE;
                    enterState(AIState.CHASE, phaseTwoActivated ? 0.28 : 0.42);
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
        if (absDx <= 135.0) {
            vx = 0.0;
            currentPattern = (patternCounter % 3 == 2)
                ? AttackPattern.CORE_SLAM
                : AttackPattern.TITAN_CLEAVE;
            patternCounter++;
            double tele = (currentPattern == AttackPattern.CORE_SLAM) ? 0.65 : 0.56;
            enterState(AIState.TELEGRAPH, tele);
        } else if (absDx <= 540.0 && stateTimer <= 0.0) {
            vx = 0.0;
            currentPattern = (patternCounter % 2 == 0)
                ? AttackPattern.PLASMA_VOLLEY
                : AttackPattern.CORE_SLAM;
            patternCounter++;
            aimDirX = dx / dist;
            aimDirY = dy / dist;
            double tele = (currentPattern == AttackPattern.PLASMA_VOLLEY) ? 0.54 : 0.64;
            enterState(AIState.TELEGRAPH, tele);
        } else {
            vx = facingRight ? CHASE_SPEED_P1 : -CHASE_SPEED_P1;
        }
    }

    private void updatePhase2Decision(double absDx, double dx, double dy, double dist) {
        if (absDx <= 145.0 && stateTimer <= 0.0) {
            vx = 0.0;
            currentPattern = (patternCounter % 3 == 0)
                ? AttackPattern.TITAN_CLEAVE
                : AttackPattern.OVERDRIVE_DASH;
            patternCounter++;
            double tele = (currentPattern == AttackPattern.TITAN_CLEAVE) ? 0.46 : 0.50;
            enterState(AIState.TELEGRAPH, tele);
        } else if (stateTimer <= 0.0) {
            vx = 0.0;
            int cycle = patternCounter % 3;
            patternCounter++;
            if (cycle == 0) {
                currentPattern = AttackPattern.SWEEPING_LASER;
                sweepLaserY = floorY - 56.0;
                enterState(AIState.TELEGRAPH, 0.72);
            } else if (cycle == 1) {
                currentPattern = AttackPattern.OVERDRIVE_DASH;
                enterState(AIState.TELEGRAPH, 0.50);
            } else {
                currentPattern = AttackPattern.ORBITAL_BARRAGE;
                aimDirX = dx / dist;
                aimDirY = dy / dist;
                enterState(AIState.TELEGRAPH, 0.58);
            }
        } else {
            vx = facingRight ? CHASE_SPEED_P2 : -CHASE_SPEED_P2;
        }
    }

    private void beginPatternAttack() {
        playerHitThisAttack = false;

        switch (currentPattern) {
            case TITAN_CLEAVE:
                vx = facingRight ? 310.0 : -310.0;
                activeAttackDamage = 32;
                activeAttackKnockback = facingRight ? 380.0 : -380.0;
                enterState(AIState.ATTACK, 0.22);
                requestCameraShake(4.8, 0.14);
                break;

            case PLASMA_VOLLEY: {
                double baseA = Math.atan2(aimDirY, aimDirX);
                double[] spread = { -0.22, 0.0, 0.22 };
                for (double off : spread) {
                    double a = baseA + off;
                    spawnProjectile(Projectile.createEnemyBolt(
                        getCenterX() - 8, y + 36,
                        Math.cos(a) * 560.0, Math.sin(a) * 560.0,
                        20, new Color(239, 68, 68)
                    ));
                }
                enterState(AIState.ATTACK, 0.16);
                requestCameraShake(3.2, 0.10);
                break;
            }

            case CORE_SLAM:
                vx = 0.0;
                activeAttackDamage = 28;
                activeAttackKnockback = facingRight ? 360.0 : -360.0;
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 48, floorY, false, 24));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 24));
                enterState(AIState.ATTACK, 0.24);
                requestCameraShake(8.0, 0.24);
                break;

            case SWEEPING_LASER: {
                vx = 0.0;
                double laserX = facingRight ? (x + width - 4) : arenaMinX;
                double laserW = facingRight
                    ? Math.max(120.0, arenaMaxX - (x + width - 4))
                    : Math.max(120.0, (x + 4) - arenaMinX);
                spawnProjectile(Projectile.createSweepingLaser(
                    laserX, sweepLaserY - 14.0, laserW, 28.0, facingRight, 36
                ));
                enterState(AIState.ATTACK, 0.36);
                requestCameraShake(9.0, 0.30);
                break;
            }

            case OVERDRIVE_DASH:
                vx = facingRight ? OVERDRIVE_DASH_SPEED : -OVERDRIVE_DASH_SPEED;
                activeAttackDamage = 34;
                activeAttackKnockback = facingRight ? 420.0 : -420.0;
                enterState(AIState.ATTACK, 0.42);
                requestCameraShake(5.5, 0.16);
                break;

            case ORBITAL_BARRAGE: {
                double baseA = Math.atan2(aimDirY, aimDirX);
                double[] spread = { -0.42, -0.21, 0.0, 0.21, 0.42 };
                for (double off : spread) {
                    double a = baseA + off;
                    spawnProjectile(Projectile.createEnemyBolt(
                        getCenterX() - 8, y + 32,
                        Math.cos(a) * 540.0, Math.sin(a) * 540.0,
                        18, new Color(251, 146, 60)
                    ));
                }
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 48, floorY, false, 22));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, 22));
                enterState(AIState.ATTACK, 0.20);
                requestCameraShake(6.5, 0.20);
                break;
            }

            default:
                enterState(AIState.RECOVERY, 0.6);
                break;
        }
        syncAttackHitbox();
    }

    private void updatePatternAttack(double dt) {
        if (currentPattern == AttackPattern.TITAN_CLEAVE) {
            vx *= Math.pow(0.08, dt);
        } else if (currentPattern == AttackPattern.OVERDRIVE_DASH) {
            vx = facingRight ? OVERDRIVE_DASH_SPEED : -OVERDRIVE_DASH_SPEED;
            if ((facingRight && x + width >= arenaMaxX - 6) || (!facingRight && x <= arenaMinX + 6)) {
                stateTimer = 0.0;
                requestCameraShake(7.5, 0.20);
            }
        }
    }

    private double computeRecoveryDuration() {
        switch (currentPattern) {
            case SWEEPING_LASER: return 0.96;
            case OVERDRIVE_DASH: return 0.86;
            case ORBITAL_BARRAGE: return 0.88;
            case CORE_SLAM: return 0.82;
            case TITAN_CLEAVE: return phaseTwoActivated ? 0.66 : 0.76;
            default: return 0.74;
        }
    }

    private void syncAttackHitbox() {
        if (currentPattern == AttackPattern.TITAN_CLEAVE) {
            double rw = 102.0;
            double rh = 74.0;
            double hx = facingRight ? (x + width - 8) : (x - rw + 8);
            activeAttackHitbox = new Rectangle2D.Double(hx, y + 16, rw, rh);
        } else if (currentPattern == AttackPattern.CORE_SLAM) {
            activeAttackHitbox = new Rectangle2D.Double(x - 42, y + height - 48, width + 84, 48);
        } else if (currentPattern == AttackPattern.OVERDRIVE_DASH) {
            activeAttackHitbox = new Rectangle2D.Double(x - 14, y + 10, width + 28, height - 12);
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

        // Aura dramatis saat transisi Fase 2 (SOVEREIGN OVERDRIVE)
        if (phaseTransitioning) {
            int ring = (int) (18 + 26 * (1.0 - transitionTimer / 1.15));
            g2.setColor(new Color(239, 68, 68, 95));
            g2.fillRect(sx - ring, sy - ring, sw + ring * 2, sh + ring * 2);
            g2.setColor(new Color(250, 204, 21, 210));
            g2.drawRect(sx - ring, sy - ring, sw + ring * 2, sh + ring * 2);

            g2.setFont(new Font("Consolas", Font.BOLD, 16));
            g2.setColor(new Color(250, 204, 21));
            g2.drawString("OVERDRIVE ENGAGED!", sx - 42, sy - 24);
        }

        // Visual Telegraph per pola serangan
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
            } else if (currentPattern == AttackPattern.OVERDRIVE_DASH) {
                g2.setColor(new Color(239, 68, 68, 125));
                int lx = facingRight ? (sx + sw) : (sx - 340);
                g2.fillRect(lx, sy + sh / 2 - 5, 340, 10);
                g2.setColor(new Color(250, 204, 21));
                g2.drawRect(lx, sy + sh / 2 - 5, 340, 10);
            } else if (currentPattern == AttackPattern.TITAN_CLEAVE) {
                g2.setColor(new Color(250, 204, 21));
                int wx = facingRight ? (sx - 10) : (sx + sw - 6);
                g2.fillRect(wx, sy - 26, 16, 56);
                g2.setColor(new Color(254, 249, 195));
                g2.fillRect(wx + 4, sy - 22, 8, 48);
            } else if (currentPattern == AttackPattern.CORE_SLAM) {
                g2.setColor(new Color(239, 68, 68, 130));
                g2.fillRect(sx - 64, sy + sh - 10, sw + 128, 10);
                g2.setColor(new Color(250, 204, 21));
                g2.fillRect(sx - 44, sy + sh - 14, sw + 88, 4);
            } else if (currentPattern == AttackPattern.PLASMA_VOLLEY || currentPattern == AttackPattern.ORBITAL_BARRAGE) {
                int cx = sx + sw / 2;
                int cy = sy + 36;
                double baseA = Math.atan2(aimDirY, aimDirX);
                double[] lines = (currentPattern == AttackPattern.ORBITAL_BARRAGE)
                    ? new double[] { -0.42, -0.21, 0.0, 0.21, 0.42 }
                    : new double[] { -0.22, 0.0, 0.22 };
                g2.setColor(new Color(250, 204, 21, 155));
                for (double off : lines) {
                    double a = baseA + off;
                    g2.drawLine(cx, cy, (int) (cx + Math.cos(a) * 260), (int) (cy + Math.sin(a) * 260));
                }
            }
        }

        // Aura overdrive permanen di Fase 2
        if (phaseTwoActivated && !phaseTransitioning) {
            g2.setColor(new Color(220, 38, 38, (int) (35 + 35 * pulse)));
            g2.fillRect(sx - 12, sy - 8, sw + 24, sh + 10);
        }

        // Kaki Mech SOVEREIGN
        g2.setColor(new Color(18, 18, 28));
        g2.fillRect(sx + 6, sy + sh - 24, 22, 24);
        g2.fillRect(sx + sw - 28, sy + sh - 24, 22, 24);
        g2.setColor(phaseTwoActivated ? new Color(250, 204, 21) : new Color(239, 68, 68));
        g2.fillRect(sx + 10, sy + sh - 18, 14, 4);
        g2.fillRect(sx + sw - 24, sy + sh - 18, 14, 4);

        // Chassis Utama Mech
        Color hull = !engaged ? new Color(48, 36, 52)
                   : (aiState == AIState.RECOVERY ? new Color(82, 36, 52)
                   : (phaseTwoActivated ? new Color(153, 27, 27) : new Color(98, 22, 42)));
        g2.setColor(hull);
        g2.fillRect(sx + 2, sy + 20, sw - 4, sh - 42);
        g2.setColor(new Color(20, 14, 26));
        g2.fillRect(sx + 14, sy + 30, sw - 28, 34);

        // Pelindung Bahu Bersenjata + Aksen Emas Komandan
        g2.setColor(new Color(51, 58, 74));
        g2.fillRect(sx - 10, sy + 16, 18, 30);
        g2.fillRect(sx + sw - 8, sy + 16, 18, 30);
        g2.setColor(new Color(250, 204, 21));
        g2.fillRect(sx - 10, sy + 16, 18, 5);
        g2.fillRect(sx + sw - 8, sy + 16, 18, 5);

        // Reaktor Inti SOVEREIGN di Dada
        Color coreColor = phaseTwoActivated
            ? new Color(250, 204, 21, (int) (190 + 65 * pulse))
            : new Color(239, 68, 68, (int) (185 + 70 * pulse));
        g2.setColor(coreColor);
        g2.fillRect(sx + sw / 2 - 11, sy + 38, 22, 18);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx + sw / 2 - 5, sy + 43, 10, 8);

        // Kokpit / Kepala Mech dengan Tanduk Sensor
        g2.setColor(new Color(34, 22, 38));
        g2.fillRect(sx + 14, sy + 2, sw - 28, 20);
        g2.setColor(new Color(250, 204, 21));
        g2.fillRect(sx + 16, sy - 6, 6, 10);
        g2.fillRect(sx + sw - 22, sy - 6, 6, 10);

        g2.setColor(phaseTwoActivated ? new Color(250, 204, 21) : new Color(239, 68, 68));
        int visorX = facingRight ? (sx + sw - 32) : (sx + 16);
        g2.fillRect(visorX, sy + 8, 16, 6);

        // Hitbox Serangan Aktif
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

        // White Hit-Flash modern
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