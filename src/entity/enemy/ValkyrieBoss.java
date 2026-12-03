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
 * Mini-Boss 2 (Sektor 3): VALKYRIE-07 // AERIAL INTERCEPTOR
 * Evolusi Pola & AI per Difficulty:
 * - Normal+: Predictive Dive Strike, 5-Bolt Fan Wave, 4-Shot Predictive Orbital Lock
 * - Hard+: Double Cross-Slash (P2), Dive Strike + Mortar Embers, Evasive Sidestep
 * - Very Hard/Extreme: Double Cross-Slash sejak P1, 3-Wave Fan, 5-6 Shot Orbital + Spread Finisher
 */
public class ValkyrieBoss extends Boss {

    private enum AttackPattern {
        NONE,
        FAN_BARRAGE,
        DIVE_STRIKE,
        CROSS_SLASH,
        ORBITAL_LOCK
    }

    private final double floorY;
    private final double hoverBaseY;
    private AttackPattern currentPattern = AttackPattern.NONE;
    private int patternCounter = 0;

    private double hoverPhase = 0.0;
    private double aimDirX = -1.0;
    private double aimDirY = 0.25;
    private double diveTargetX;
    private double diveTargetY;
    private boolean landedFromDive = false;
    private double subActionTimer = 0.0;
    private int subActionCount = 0;
    private int crossSlashPassesLeft = 0;

    public ValkyrieBoss(double x, double floorY, double arenaMinX, double arenaMaxX, double triggerX) {
        super(
            "VALKYRIE-07  //  AERIAL INTERCEPTOR",
            x, floorY - 145.0, 48.0, 64.0,
            480, 240,
            arenaMinX, arenaMaxX, triggerX
        );
        this.floorY = floorY;
        this.hoverBaseY = floorY - 140.0;
    }

    @Override
    public String getEnemyName() { return "VALKYRIE-07"; }

    @Override
    protected void onBossReset() {
        currentPattern = AttackPattern.NONE;
        patternCounter = 0;
        landedFromDive = false;
        subActionTimer = 0.0;
        subActionCount = 0;
        crossSlashPassesLeft = 0;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        hoverPhase += dt * 4.2;

        if (!engaged) {
            y = hoverBaseY + Math.sin(hoverPhase) * 8.0;
            return;
        }

        double phaseScale = (getPhase() == 2) ? 0.88 : 1.0;
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double dist = Math.max(1.0, Math.hypot(dx, dy));

        switch (aiState) {
            case PATROL:
                enterState(AIState.CHASE, scaledRecovery(0.85));
                break;

            case CHASE:
                facingRight = dx >= 0.0;
                double offsetPref = difficulty.hasEvasiveAI() ? 245.0 : 215.0;
                double preferredX = player.getCenterX() + (facingRight ? -offsetPref : offsetPref);
                preferredX = Math.max(arenaMinX + 40, Math.min(arenaMaxX - width - 40, preferredX));
                double moveX = preferredX - x;
                double maxChaseSpd = scaledMoveSpeed(215.0);
                vx = Math.max(-maxChaseSpd, Math.min(maxChaseSpd, moveX * 3.0));
                x += vx * dt;

                double targetHoverY = hoverBaseY + Math.sin(hoverPhase) * 10.0;
                y += (targetHoverY - y) * Math.min(1.0, dt * 4.4);

                stateTimer -= dt;
                if (stateTimer <= 0.0 || (difficulty.canPunishHeal() && player.isHealing() && stateTimer <= 0.30)) {
                    chooseNextPattern(player, phaseScale);
                }
                break;

            case TELEGRAPH:
                vx *= 0.80;
                if (currentPattern == AttackPattern.FAN_BARRAGE || currentPattern == AttackPattern.ORBITAL_LOCK) {
                    if (stateTimer > 0.24) {
                        facingRight = dx >= 0.0;
                        double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, scaledProjSpeed(380.0));
                        aimDirX = aim[0];
                        aimDirY = aim[1];
                    }
                    y += (hoverBaseY - y) * Math.min(1.0, dt * 4.0);
                } else if (currentPattern == AttackPattern.DIVE_STRIKE) {
                    double apexY = floorY - 235.0;
                    y += (apexY - y) * Math.min(1.0, dt * 5.0);
                    if (stateTimer > 0.24) {
                        facingRight = dx >= 0.0;
                        double predX = player.getX() + player.getVx() * 0.34 * difficulty.getLeadFactor();
                        diveTargetX = Math.max(arenaMinX + 20, Math.min(arenaMaxX - width - 20, predX));
                        diveTargetY = floorY - height;
                    }
                } else if (currentPattern == AttackPattern.CROSS_SLASH) {
                    facingRight = dx >= 0.0;
                    double swoopY = floorY - height - 20.0;
                    y += (swoopY - y) * Math.min(1.0, dt * 6.5);
                }

                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    beginPatternAttack();
                }
                break;

            case ATTACK:
                stateTimer -= dt;
                updatePatternAttack(dt, player);
                if (stateTimer <= 0.0) {
                    if (currentPattern == AttackPattern.CROSS_SLASH && crossSlashPassesLeft > 1) {
                        // Hard+ P2 / Very Hard+: balik arah untuk Cross-Slash kedua!
                        crossSlashPassesLeft--;
                        facingRight = !facingRight;
                        vx = 0.0;
                        enterState(AIState.TELEGRAPH, scaledTelegraph(0.42));
                    } else {
                        vx = 0.0;
                        vy = 0.0;
                        double recTime = scaledRecovery(currentPattern == AttackPattern.DIVE_STRIKE ? 1.25
                                       : (currentPattern == AttackPattern.CROSS_SLASH ? 0.98 : 0.90)) * phaseScale;
                        enterState(AIState.RECOVERY, recTime);
                    }
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                if (landedFromDive) {
                    y = floorY - height;
                } else {
                    y += (hoverBaseY - y) * Math.min(1.0, dt * 3.0);
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    landedFromDive = false;
                    currentPattern = AttackPattern.NONE;
                    enterState(AIState.CHASE, scaledRecovery(0.85) * phaseScale);
                }
                break;
        }

        clampArena();
        if (aiState == AIState.ATTACK) {
            syncAttackHitbox();
        }
    }

    private void chooseNextPattern(PlayableCharacter player, double phaseScale) {
        int cycle = patternCounter % 4;
        patternCounter++;

        double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, scaledProjSpeed(380.0));
        aimDirX = aim[0];
        aimDirY = aim[1];

        if (cycle == 0) {
            currentPattern = AttackPattern.FAN_BARRAGE;
            enterState(AIState.TELEGRAPH, scaledTelegraph(0.68) * phaseScale);
        } else if (cycle == 1) {
            currentPattern = AttackPattern.DIVE_STRIKE;
            double predX = player.getX() + player.getVx() * 0.34 * difficulty.getLeadFactor();
            diveTargetX = Math.max(arenaMinX + 20, Math.min(arenaMaxX - width - 20, predX));
            diveTargetY = floorY - height;
            enterState(AIState.TELEGRAPH, scaledTelegraph(0.76) * phaseScale);
        } else if (cycle == 2) {
            currentPattern = AttackPattern.ORBITAL_LOCK;
            enterState(AIState.TELEGRAPH, scaledTelegraph(0.66) * phaseScale);
        } else {
            currentPattern = AttackPattern.CROSS_SLASH;
            crossSlashPassesLeft = (difficulty.getAiTier() >= 4 || (difficulty.getAiTier() >= 3 && getPhase() == 2)) ? 2 : 1;
            enterState(AIState.TELEGRAPH, scaledTelegraph(0.66) * phaseScale);
        }
    }

    private void beginPatternAttack() {
        playerHitThisAttack = false;
        landedFromDive = false;
        double fanSpeed = scaledProjSpeed(365.0);

        switch (currentPattern) {
            case FAN_BARRAGE: {
                double[] wave1 = (difficulty.getAiTier() >= 4 || (difficulty.getAiTier() >= 2 && getPhase() == 2))
                    ? new double[] { -0.46, -0.23, 0.0, 0.23, 0.46 }
                    : new double[] { -0.32, 0.0, 0.32 };
                fireFanWave(wave1, fanSpeed);

                if (difficulty.getAiTier() >= 5) {
                    subActionCount = 2;
                    subActionTimer = 0.30;
                    enterState(AIState.ATTACK, 0.70);
                } else if (getPhase() == 2 || difficulty.getAiTier() >= 2) {
                    subActionCount = 1;
                    subActionTimer = Math.max(0.28, 0.38 - difficulty.getAiTier() * 0.02);
                    enterState(AIState.ATTACK, 0.48);
                } else {
                    subActionCount = 0;
                    enterState(AIState.ATTACK, 0.18);
                }
                break;
            }

            case DIVE_STRIKE: {
                double ddx = diveTargetX - x;
                double ddy = diveTargetY - y;
                double dlen = Math.max(1.0, Math.hypot(ddx, ddy));
                double diveSpeed = scaledMoveSpeed(610.0);
                vx = (ddx / dlen) * diveSpeed;
                vy = (ddy / dlen) * diveSpeed;
                activeAttackDamage = scaledDamage(18);
                activeAttackKnockback = (vx >= 0 ? 290.0 : -290.0);
                enterState(AIState.ATTACK, 0.64);
                break;
            }

            case CROSS_SLASH: {
                double csSpeed = scaledMoveSpeed(540.0);
                vx = facingRight ? csSpeed : -csSpeed;
                vy = 0.0;
                subActionTimer = 0.14;
                activeAttackDamage = scaledDamage(15);
                activeAttackKnockback = facingRight ? 270.0 : -270.0;
                enterState(AIState.ATTACK, 0.56);
                requestCameraShake(4.0, 0.14);
                break;
            }

            case ORBITAL_LOCK: {
                subActionCount = 3
                    + (difficulty.getAiTier() >= 2 ? 1 : 0)
                    + (difficulty.getAiTier() >= 4 ? 1 : 0)
                    + (difficulty.getAiTier() >= 5 ? 1 : 0);
                subActionTimer = 0.0;
                double gap = Math.max(0.15, 0.24 - difficulty.getAiTier() * 0.018);
                enterState(AIState.ATTACK, subActionCount * gap + 0.08);
                break;
            }

            default:
                enterState(AIState.RECOVERY, scaledRecovery(0.8));
                break;
        }
        syncAttackHitbox();
    }

    private void fireFanWave(double[] offsets, double speed) {
        double baseAngle = Math.atan2(aimDirY, aimDirX);
        for (double off : offsets) {
            double a = baseAngle + off;
            spawnProjectile(Projectile.createEnemyBolt(
                getCenterX() - 8, getCenterY() - 4,
                Math.cos(a) * speed, Math.sin(a) * speed,
                scaledDamage(12), new Color(192, 132, 252)
            ));
        }
    }

    private void updatePatternAttack(double dt, PlayableCharacter player) {
        if (currentPattern == AttackPattern.FAN_BARRAGE && subActionCount > 0) {
            subActionTimer -= dt;
            if (subActionTimer <= 0.0) {
                subActionCount--;
                double[] wave = (subActionCount == 1)
                    ? new double[] { -0.34, -0.11, 0.11, 0.34 }
                    : ((difficulty.getAiTier() >= 4)
                        ? new double[] { -0.36, -0.12, 0.12, 0.36 }
                        : new double[] { -0.16, 0.16 });
                fireFanWave(wave, scaledProjSpeed(355.0));
                subActionTimer = 0.30;
            }
        } else if (currentPattern == AttackPattern.ORBITAL_LOCK && subActionCount > 0) {
            subActionTimer -= dt;
            if (subActionTimer <= 0.0) {
                double boltSpeed = scaledProjSpeed(395.0);
                double[] aim = computePredictedAim(getCenterX(), getCenterY(), player, boltSpeed);
                if (subActionCount == 1 && difficulty.getAiTier() >= 4) {
                    double baseA = Math.atan2(aim[1], aim[0]);
                    for (double off : new double[] { -0.22, 0.0, 0.22 }) {
                        spawnProjectile(Projectile.createEnemyBolt(
                            getCenterX() - 8, getCenterY() - 4,
                            Math.cos(baseA + off) * boltSpeed, Math.sin(baseA + off) * boltSpeed,
                            scaledDamage(12), new Color(244, 114, 182)
                        ));
                    }
                } else {
                    spawnProjectile(Projectile.createEnemyBolt(
                        getCenterX() - 8, getCenterY() - 4,
                        aim[0] * boltSpeed, aim[1] * boltSpeed,
                        scaledDamage(12), new Color(244, 114, 182)
                    ));
                }
                subActionCount--;
                subActionTimer = Math.max(0.15, 0.24 - difficulty.getAiTier() * 0.018);
            }
        } else if (currentPattern == AttackPattern.DIVE_STRIKE) {
            x += vx * dt;
            y += vy * dt;
            if (y >= floorY - height) {
                y = floorY - height;
                vx = 0.0;
                vy = 0.0;
                landedFromDive = true;
                stateTimer = 0.0;
                double swSpeed = scaledProjSpeed(380.0);
                spawnProjectile(Projectile.createFloorShockwave(getCenterX() - 44, floorY, false, scaledDamage(13), swSpeed));
                spawnProjectile(Projectile.createFloorShockwave(getCenterX(), floorY, true, scaledDamage(13), swSpeed));
                if (difficulty.getAiTier() >= 3) {
                    spawnProjectile(Projectile.createArcingMortar(getCenterX() - 9, y + 10, -220.0, -480.0, scaledDamage(12), new Color(244, 114, 182)));
                    spawnProjectile(Projectile.createArcingMortar(getCenterX() - 9, y + 10, 220.0, -480.0, scaledDamage(12), new Color(244, 114, 182)));
                }
                requestCameraShake(7.0, 0.20);
            }
        } else if (currentPattern == AttackPattern.CROSS_SLASH) {
            x += vx * dt;
            subActionTimer -= dt;
            if (subActionTimer <= 0.0) {
                subActionTimer = Math.max(0.12, 0.22 - difficulty.getAiTier() * 0.02);
                spawnProjectile(Projectile.createEnemyBolt(
                    getCenterX() - 8, y + height - 16,
                    0.0, scaledProjSpeed(220.0), scaledDamage(12), new Color(244, 114, 182)
                ));
            }
            if ((facingRight && x + width >= arenaMaxX - 6) || (!facingRight && x <= arenaMinX + 6)) {
                stateTimer = 0.0;
            }
        }
    }

    private void syncAttackHitbox() {
        if (currentPattern == AttackPattern.DIVE_STRIKE || currentPattern == AttackPattern.CROSS_SLASH) {
            activeAttackHitbox = new Rectangle2D.Double(x - 8, y - 2, width + 16, height + 4);
        } else {
            activeAttackHitbox = null;
        }
    }

    private void clampArena() {
        if (x < arenaMinX) x = arenaMinX;
        if (x + width > arenaMaxX) x = arenaMaxX - width;
        if (y < 90.0) y = 90.0;
        if (y + height > floorY) y = floorY - height;
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        if (!isAlive() || !camera.isVisible(new Rectangle2D.Double(x - 160, y - 80, width + 320, height + 260))) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);
        int cx = sx + sw / 2;
        int cy = sy + sh / 2;
        boolean overdrive = (getPhase() == 2);

        if (aiState == AIState.TELEGRAPH) {
            if (currentPattern == AttackPattern.DIVE_STRIKE) {
                int tx = camera.worldToScreenX(diveTargetX + width * 0.5);
                int ty = camera.worldToScreenY(floorY);
                g2.setColor(new Color(239, 68, 68, 170));
                g2.drawLine(cx, cy, tx, ty);
                g2.setColor(new Color(250, 204, 21));
                g2.drawRect(tx - 24, ty - 8, 48, 8);
            } else if (currentPattern == AttackPattern.FAN_BARRAGE) {
                double baseAngle = Math.atan2(aimDirY, aimDirX);
                g2.setColor(new Color(250, 204, 21, 155));
                for (double off : new double[] { -0.32, 0.0, 0.32 }) {
                    double a = baseAngle + off;
                    g2.drawLine(cx, cy, (int) (cx + Math.cos(a) * 240), (int) (cy + Math.sin(a) * 240));
                }
            } else if (currentPattern == AttackPattern.ORBITAL_LOCK) {
                g2.setColor(new Color(244, 114, 182, 180));
                g2.drawOval(cx - 26, cy - 26, 52, 52);
                g2.drawLine(cx, cy, (int) (cx + aimDirX * 260), (int) (cy + aimDirY * 260));
            } else if (currentPattern == AttackPattern.CROSS_SLASH) {
                g2.setColor(new Color(244, 114, 182, 130));
                int lx = facingRight ? (sx + sw) : (sx - 280);
                g2.fillRect(lx, cy - 3, 280, 6);
            }
        }

        Color wingColor = !engaged ? new Color(100, 116, 139, 130)
                        : (overdrive ? new Color(244, 63, 94, 190) : new Color(192, 132, 252, 185));
        int wingFlap = (int) Math.round(Math.sin(hoverPhase * 1.6) * 5.0);
        g2.setColor(wingColor);
        g2.fillRect(sx - 22, sy + 10 + wingFlap, 22, 12);
        g2.fillRect(sx - 14, sy + 24 + wingFlap, 14, 8);
        g2.fillRect(sx + sw, sy + 10 + wingFlap, 22, 12);
        g2.fillRect(sx + sw, sy + 24 + wingFlap, 14, 8);

        Color armor = !engaged ? new Color(55, 48, 72)
                    : (aiState == AIState.RECOVERY ? new Color(76, 48, 92) : new Color(107, 33, 168));
        g2.setColor(new Color(20, 16, 34));
        g2.fillRect(sx + 10, sy + sh - 16, 10, 16);
        g2.fillRect(sx + sw - 20, sy + sh - 16, 10, 16);

        g2.setColor(armor);
        g2.fillRect(sx + 6, sy + 16, sw - 12, sh - 30);
        g2.setColor(new Color(244, 114, 182));
        g2.fillRect(sx + sw / 2 - 4, sy + 24, 8, 16);

        g2.setColor(new Color(38, 22, 58));
        g2.fillRect(sx + 10, sy, sw - 20, 16);
        g2.setColor(aiState == AIState.TELEGRAPH ? new Color(250, 204, 21) : new Color(244, 114, 182));
        int visorX = facingRight ? (sx + sw - 22) : (sx + 12);
        g2.fillRect(visorX, sy + 5, 10, 5);

        if (aiState == AIState.ATTACK && activeAttackHitbox != null) {
            int ax = camera.worldToScreenX(activeAttackHitbox.x);
            int ay = camera.worldToScreenY(activeAttackHitbox.y);
            int aw = (int) Math.round(activeAttackHitbox.width);
            int ah = (int) Math.round(activeAttackHitbox.height);
            g2.setColor(new Color(244, 114, 182, 115));
            g2.fillRect(ax, ay, aw, ah);
            g2.setColor(new Color(253, 242, 248));
            g2.drawRect(ax, ay, aw - 1, ah - 1);
        }

        if (hitFlashTimer > 0.0) {
            int alpha = (int) Math.round(235 * (hitFlashTimer / HIT_FLASH_DURATION));
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, alpha))));
            g2.fillRect(sx + 10, sy, sw - 20, 16);
            g2.fillRect(sx + 6, sy + 16, sw - 12, sh - 30);
            g2.fillRect(sx + 10, sy + sh - 16, 10, 16);
            g2.fillRect(sx + sw - 20, sy + sh - 16, 10, 16);
        }

        renderHealthBarAndTelegraph(g2, camera);
    }
}