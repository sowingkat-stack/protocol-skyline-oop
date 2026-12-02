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
 * 3 Pola Serangan Soulslike: Plasma Fan Barrage, Crimson Dive Strike, dan Skyline Cross-Slash.
 */
public class ValkyrieBoss extends Boss {

    private enum AttackPattern {
        NONE,
        FAN_BARRAGE,
        DIVE_STRIKE,
        CROSS_SLASH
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
    private double swoopBoltTimer = 0.0;

    public ValkyrieBoss(double x, double floorY, double arenaMinX, double arenaMaxX, double triggerX) {
        super(
            "VALKYRIE-07  //  AERIAL INTERCEPTOR",
            x, floorY - 150.0, 48.0, 64.0,
            380, 200,
            arenaMinX, arenaMaxX, triggerX
        );
        this.floorY = floorY;
        this.hoverBaseY = floorY - 145.0; // Ketinggian taktis: ancaman udara yang tetap terjangkau Double Jump & Anti-Air
    }

    @Override
    public String getEnemyName() { return "VALKYRIE-07"; }

    @Override
    protected void onBossReset() {
        currentPattern = AttackPattern.NONE;
        patternCounter = 0;
        landedFromDive = false;
        swoopBoltTimer = 0.0;
    }

    @Override
    public void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY) {
        if (!isAlive()) {
            return;
        }
        updateCommonTimers(dt);
        hoverPhase += dt * 4.5;

        if (!engaged) {
            y = hoverBaseY + Math.sin(hoverPhase) * 8.0;
            return;
        }

        double speedScale = (getPhase() == 2) ? 0.85 : 1.0;
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double dist = Math.max(1.0, Math.hypot(dx, dy));

        switch (aiState) {
            case PATROL:
                enterState(AIState.CHASE, 0.75);
                break;

            case CHASE:
                facingRight = dx >= 0.0;
                // Melayang ke jarak taktis di atas/samping pemain
                double preferredX = player.getCenterX() + (facingRight ? -210.0 : 210.0);
                preferredX = Math.max(arenaMinX + 40, Math.min(arenaMaxX - width - 40, preferredX));
                double moveX = preferredX - x;
                vx = Math.max(-240.0, Math.min(240.0, moveX * 3.0));
                x += vx * dt;

                double targetHoverY = hoverBaseY + Math.sin(hoverPhase) * 10.0;
                y += (targetHoverY - y) * Math.min(1.0, dt * 4.8);

                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    chooseNextPattern(player, dx, dy, dist, speedScale);
                }
                break;

            case TELEGRAPH:
                vx *= 0.80;
                if (currentPattern == AttackPattern.FAN_BARRAGE) {
                    if (stateTimer > 0.22) {
                        facingRight = dx >= 0.0;
                        aimDirX = dx / dist;
                        aimDirY = dy / dist;
                    }
                    y += (hoverBaseY - y) * Math.min(1.0, dt * 4.0);
                } else if (currentPattern == AttackPattern.DIVE_STRIKE) {
                    // Naik sedikit saat mengunci target lantai
                    double apexY = floorY - 235.0;
                    y += (apexY - y) * Math.min(1.0, dt * 5.0);
                    if (stateTimer > 0.24) {
                        facingRight = dx >= 0.0;
                        diveTargetX = Math.max(arenaMinX + 20, Math.min(arenaMaxX - width - 20, player.getX()));
                        diveTargetY = floorY - height;
                    }
                } else if (currentPattern == AttackPattern.CROSS_SLASH) {
                    facingRight = dx >= 0.0;
                    double swoopY = floorY - height - 18.0;
                    y += (swoopY - y) * Math.min(1.0, dt * 7.0);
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
                    vy = 0.0;
                    double recTime = (currentPattern == AttackPattern.DIVE_STRIKE ? 0.98
                                   : (currentPattern == AttackPattern.CROSS_SLASH ? 0.80 : 0.68)) * speedScale;
                    enterState(AIState.RECOVERY, recTime);
                }
                break;

            case RECOVERY:
                vx *= 0.80;
                if (landedFromDive) {
                    // Tetap di lantai selama Dive Strike recovery -> jendela punish emas untuk semua unit!
                    y = floorY - height;
                } else {
                    y += (hoverBaseY - y) * Math.min(1.0, dt * 3.0);
                }
                stateTimer -= dt;
                if (stateTimer <= 0.0) {
                    landedFromDive = false;
                    currentPattern = AttackPattern.NONE;
                    enterState(AIState.CHASE, 0.72 * speedScale);
                }
                break;
        }

        clampArena();
        if (aiState == AIState.ATTACK) {
            syncAttackHitbox();
        }
    }

    private void chooseNextPattern(PlayableCharacter player, double dx, double dy, double dist, double speedScale) {
        int cycle = patternCounter % 3;
        patternCounter++;

        if (cycle == 0) {
            currentPattern = AttackPattern.FAN_BARRAGE;
            aimDirX = dx / dist;
            aimDirY = dy / dist;
            enterState(AIState.TELEGRAPH, 0.56 * speedScale);
        } else if (cycle == 1) {
            currentPattern = AttackPattern.DIVE_STRIKE;
            diveTargetX = Math.max(arenaMinX + 20, Math.min(arenaMaxX - width - 20, player.getX()));
            diveTargetY = floorY - height;
            enterState(AIState.TELEGRAPH, 0.64 * speedScale);
        } else {
            currentPattern = AttackPattern.CROSS_SLASH;
            enterState(AIState.TELEGRAPH, 0.52 * speedScale);
        }
    }

    private void beginPatternAttack() {
        playerHitThisAttack = false;
        landedFromDive = false;

        switch (currentPattern) {
            case FAN_BARRAGE:
                // Tembak 3 proyektil plasma menyebar (sudut -18, 0, +18 derajat)
                double baseAngle = Math.atan2(aimDirY, aimDirX);
                double[] offsets = { -0.30, 0.0, 0.30 };
                double boltSpeed = 520.0;
                for (double off : offsets) {
                    double a = baseAngle + off;
                    spawnProjectile(Projectile.createEnemyBolt(
                        getCenterX() - 8, getCenterY() - 4,
                        Math.cos(a) * boltSpeed, Math.sin(a) * boltSpeed,
                        18, new Color(192, 132, 252)
                    ));
                }
                enterState(AIState.ATTACK, 0.16);
                break;

            case DIVE_STRIKE:
                double ddx = diveTargetX - x;
                double ddy = diveTargetY - y;
                double dlen = Math.max(1.0, Math.hypot(ddx, ddy));
                double diveSpeed = 760.0;
                vx = (ddx / dlen) * diveSpeed;
                vy = (ddy / dlen) * diveSpeed;
                activeAttackDamage = 30;
                activeAttackKnockback = (vx >= 0 ? 340.0 : -340.0);
                enterState(AIState.ATTACK, 0.55);
                break;

            case CROSS_SLASH:
                vx = facingRight ? 660.0 : -660.0;
                vy = 0.0;
                swoopBoltTimer = 0.14;
                activeAttackDamage = 24;
                activeAttackKnockback = facingRight ? 320.0 : -320.0;
                enterState(AIState.ATTACK, 0.44);
                requestCameraShake(4.0, 0.14);
                break;

            default:
                enterState(AIState.RECOVERY, 0.5);
                break;
        }
        syncAttackHitbox();
    }

    private void updatePatternAttack(double dt) {
        if (currentPattern == AttackPattern.DIVE_STRIKE) {
            x += vx * dt;
            y += vy * dt;
            if (y >= floorY - height) {
                y = floorY - height;
                vx = 0.0;
                vy = 0.0;
                landedFromDive = true;
                stateTimer = 0.0;
                requestCameraShake(7.5, 0.22);
            }
        } else if (currentPattern == AttackPattern.CROSS_SLASH) {
            x += vx * dt;
            swoopBoltTimer -= dt;
            if (swoopBoltTimer <= 0.0) {
                swoopBoltTimer = 0.18;
                spawnProjectile(Projectile.createEnemyBolt(
                    getCenterX() - 8, y + height - 16,
                    0.0, 320.0, 16, new Color(244, 114, 182)
                ));
            }
            if ((facingRight && x + width >= arenaMaxX - 6) || (!facingRight && x <= arenaMinX + 6)) {
                stateTimer = 0.0;
            }
        }
    }

    private void syncAttackHitbox() {
        if (currentPattern == AttackPattern.DIVE_STRIKE || currentPattern == AttackPattern.CROSS_SLASH) {
            activeAttackHitbox = new Rectangle2D.Double(x - 10, y - 4, width + 20, height + 8);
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

        // Visual Telegraph per pola serangan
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
                for (double off : new double[] { -0.30, 0.0, 0.30 }) {
                    double a = baseAngle + off;
                    g2.drawLine(cx, cy, (int) (cx + Math.cos(a) * 240), (int) (cy + Math.sin(a) * 240));
                }
            } else if (currentPattern == AttackPattern.CROSS_SLASH) {
                g2.setColor(new Color(244, 114, 182, 130));
                int lx = facingRight ? (sx + sw) : (sx - 280);
                g2.fillRect(lx, cy - 3, 280, 6);
            }
        }

        // Sayap energi cyber-valkyrie
        Color wingColor = !engaged ? new Color(100, 116, 139, 130)
                        : (overdrive ? new Color(244, 63, 94, 190) : new Color(192, 132, 252, 185));
        int wingFlap = (int) Math.round(Math.sin(hoverPhase * 1.6) * 5.0);
        g2.setColor(wingColor);
        g2.fillRect(sx - 22, sy + 10 + wingFlap, 22, 12);
        g2.fillRect(sx - 14, sy + 24 + wingFlap, 14, 8);
        g2.fillRect(sx + sw, sy + 10 + wingFlap, 22, 12);
        g2.fillRect(sx + sw, sy + 24 + wingFlap, 14, 8);

        // Siluet tubuh ramping VALKYRIE-07
        Color armor = !engaged ? new Color(55, 48, 72)
                    : (aiState == AIState.RECOVERY ? new Color(76, 48, 92) : new Color(107, 33, 168));
        g2.setColor(new Color(20, 16, 34));
        g2.fillRect(sx + 10, sy + sh - 16, 10, 16);
        g2.fillRect(sx + sw - 20, sy + sh - 16, 10, 16);

        g2.setColor(armor);
        g2.fillRect(sx + 6, sy + 16, sw - 12, sh - 30);
        g2.setColor(new Color(244, 114, 182));
        g2.fillRect(sx + sw / 2 - 4, sy + 24, 8, 16);

        // Helm & Visor
        g2.setColor(new Color(38, 22, 58));
        g2.fillRect(sx + 10, sy, sw - 20, 16);
        g2.setColor(aiState == AIState.TELEGRAPH ? new Color(250, 204, 21) : new Color(244, 114, 182));
        int visorX = facingRight ? (sx + sw - 22) : (sx + 12);
        g2.fillRect(visorX, sy + 5, 10, 5);

        // Aura bilah aktif saat Dive / Cross-Slash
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

        // White Hit-Flash modern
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