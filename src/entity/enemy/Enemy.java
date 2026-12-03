package entity.enemy;

import core.Camera;
import core.Difficulty;
import core.SoundManager;
import core.SoundManager.Sfx;
import entity.Damageable;
import entity.Entity;
import entity.combat.Projectile;
import entity.player.PlayableCharacter;
import world.Platform;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

public abstract class Enemy extends Entity implements Damageable {

    public enum AIState {
        PATROL,
        CHASE,
        TELEGRAPH,
        ATTACK,
        RECOVERY
    }

    protected static final double GRAVITY = 1550.0;
    protected static final double MAX_FALL_SPEED = 980.0;
    protected static final double HIT_FLASH_DURATION = 0.13;

    protected final double spawnX;
    protected final double spawnY;

    protected final int baseMaxHp;
    protected final int baseSkillPointReward;

    protected int maxHp;
    protected int hp;
    protected int skillPointReward;
    protected boolean rewardClaimed = false;

    protected Difficulty difficulty = Difficulty.VERY_EASY;

    protected AIState aiState = AIState.PATROL;
    protected double stateTimer = 0.0;

    protected double hitFlashTimer = 0.0;
    protected double knockbackLockTimer = 0.0;
    protected boolean knockbackImmune = false;

    private int lastHitByPlayerAttackId = -1;
    private boolean lastHitWasSkill = false;

    protected Rectangle2D.Double activeAttackHitbox = null;
    protected int activeAttackDamage = 0;
    protected double activeAttackKnockback = 0.0;
    protected boolean playerHitThisAttack = false;

    private final List<Projectile> pendingProjectiles = new ArrayList<>();

    public Enemy(double x, double y, double width, double height, int maxHp, int skillPointReward) {
        super(x, y, width, height);
        this.spawnX = x;
        this.spawnY = y;
        this.baseMaxHp = maxHp;
        this.baseSkillPointReward = skillPointReward;
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.skillPointReward = skillPointReward;
    }

    public void applyDifficulty(Difficulty difficulty) {
        this.difficulty = (difficulty != null) ? difficulty : Difficulty.VERY_EASY;
        this.maxHp = this.difficulty.scaleHp(baseMaxHp);
        this.hp = this.maxHp;
        this.skillPointReward = this.difficulty.scaleSp(baseSkillPointReward);
        onDifficultyApplied();
    }

    protected void onDifficultyApplied() {}

    protected int scaledDamage(int baseDmg) { return difficulty.scaleDamage(baseDmg); }
    protected double scaledTelegraph(double baseSec) { return difficulty.scaleTelegraph(baseSec); }
    protected double scaledRecovery(double baseSec) { return difficulty.scaleRecovery(baseSec); }
    protected double scaledProjSpeed(double baseSpeed) { return difficulty.scaleProjSpeed(baseSpeed); }
    protected double scaledMoveSpeed(double baseSpeed) { return difficulty.scaleMoveSpeed(baseSpeed); }

    /**
     * AI Predictive Aiming: mengantisipasi kecepatan gerak & lompatan pemain pada difficulty Normal+.
     */
    protected double[] computePredictedAim(double originX, double originY, PlayableCharacter player, double projSpeed) {
        double dx = player.getCenterX() - originX;
        double dy = player.getCenterY() - originY;
        double dist = Math.max(1.0, Math.hypot(dx, dy));
        double lead = difficulty.getLeadFactor();
        if (lead > 0.0 && projSpeed > 1.0) {
            double flightTime = Math.min(0.65, dist / projSpeed);
            double targetX = player.getCenterX() + player.getVx() * flightTime * lead;
            double targetY = player.getCenterY() + player.getVy() * flightTime * lead * 0.50;
            dx = targetX - originX;
            dy = targetY - originY;
            dist = Math.max(1.0, Math.hypot(dx, dy));
        }
        return new double[] { dx / dist, dy / dist };
    }

    public abstract String getEnemyName();

    public abstract void updateAI(double dt, PlayableCharacter player, List<Platform> platforms, double mapWidth, double pitKillY);

    @Override
    public void update(double dt) {
        updateCommonTimers(dt);
    }

    protected void updateCommonTimers(double dt) {
        if (hitFlashTimer > 0.0) {
            hitFlashTimer = Math.max(0.0, hitFlashTimer - dt);
        }
        if (knockbackLockTimer > 0.0) {
            knockbackLockTimer = Math.max(0.0, knockbackLockTimer - dt);
        }
    }

    protected void resolveGroundPhysics(double dt, List<Platform> platforms, double mapWidth, double pitKillY) {
        x += vx * dt;
        if (x < 0.0) {
            x = 0.0;
            vx = 0.0;
        } else if (x + width > mapWidth) {
            x = mapWidth - width;
            vx = 0.0;
        }

        Rectangle2D.Double bx = getBounds();
        for (Platform p : platforms) {
            if (!p.isSolid() || p.isOneWay()) continue;
            Rectangle2D.Double pb = p.getBounds();
            if (bx.intersects(pb)) {
                if (vx > 0.0) {
                    x = pb.x - width;
                    vx = 0.0;
                } else if (vx < 0.0) {
                    x = pb.x + pb.width;
                    vx = 0.0;
                }
                bx = getBounds();
            }
        }

        vy = Math.min(MAX_FALL_SPEED, vy + GRAVITY * dt);
        double prevBottom = y + height;
        y += vy * dt;
        grounded = false;

        Rectangle2D.Double by = getBounds();
        for (Platform p : platforms) {
            if (!p.isSolid()) continue;
            Rectangle2D.Double pb = p.getBounds();
            if (by.intersects(pb)) {
                if (p.isOneWay()) {
                    if (vy >= 0.0 && prevBottom <= pb.y + 4.0) {
                        y = pb.y - height;
                        vy = 0.0;
                        grounded = true;
                        by = getBounds();
                    }
                    continue;
                }
                if (vy >= 0.0) {
                    y = pb.y - height;
                    vy = 0.0;
                    grounded = true;
                } else {
                    y = pb.y + pb.height;
                    vy = 0.0;
                }
                by = getBounds();
            }
        }

        if (y > pitKillY) {
            hp = 0;
            active = false;
        }
    }

    protected boolean hasFloorAhead(double probeX, List<Platform> platforms) {
        double footY = y + height + 6.0;
        for (Platform p : platforms) {
            if (!p.isSolid()) continue;
            Rectangle2D.Double pb = p.getBounds();
            if (probeX >= pb.x && probeX <= pb.x + pb.width
                    && footY >= pb.y && footY <= pb.y + 28.0) {
                return true;
            }
        }
        return false;
    }

    protected void enterState(AIState next, double duration) {
        this.aiState = next;
        this.stateTimer = duration;
        if (next == AIState.TELEGRAPH && this instanceof Boss) {
            SoundManager.getInstance().play(Sfx.BOSS_TELEGRAPH, 0.72f);
        }
        if (next != AIState.ATTACK) {
            this.activeAttackHitbox = null;
            this.playerHitThisAttack = false;
        }
    }

    protected void spawnProjectile(Projectile projectile) {
        pendingProjectiles.add(projectile);
        if (projectile.getType() == Projectile.Type.SHOCKWAVE) {
            SoundManager.getInstance().play(Sfx.BOSS_SLAM, 0.82f);
        } else if (projectile.getType() == Projectile.Type.SWEEPING_LASER) {
            SoundManager.getInstance().play(Sfx.BOSS_LASER, 0.95f);
        } else {
            SoundManager.getInstance().play(Sfx.ENEMY_SHOOT, 0.65f);
        }
    }

    public List<Projectile> drainPendingProjectiles() {
        if (pendingProjectiles.isEmpty()) {
            return List.of();
        }
        List<Projectile> drained = new ArrayList<>(pendingProjectiles);
        pendingProjectiles.clear();
        return drained;
    }

    public boolean tryMarkPlayerAttackHit(int attackId) {
        if (attackId <= 0 || attackId == lastHitByPlayerAttackId) {
            return false;
        }
        lastHitByPlayerAttackId = attackId;
        return true;
    }

    public boolean tryConsumeAttackHitOnPlayer() {
        if (activeAttackHitbox == null || playerHitThisAttack) {
            return false;
        }
        playerHitThisAttack = true;
        return true;
    }

    @Override
    public void takeDamage(int amount, double knockbackX) {
        if (!isAlive() || amount <= 0) {
            return;
        }
        hp = Math.max(0, hp - amount);
        hitFlashTimer = HIT_FLASH_DURATION;

        if (!knockbackImmune) {
            // Pada Hard+, musuh standar lebih tahan terpental saat sedang menyerang
            double kbScale = (aiState == AIState.ATTACK && difficulty.getAiTier() >= 3) ? 0.35 : 1.0;
            vx = knockbackX * kbScale;
            vy = Math.min(vy, -130.0 * kbScale);
            knockbackLockTimer = (difficulty.getAiTier() >= 4) ? 0.08 : 0.14;
        }

        if (hp <= 0) {
            active = false;
            activeAttackHitbox = null;
        }
    }

    public void resetToSpawn() {
        this.x = spawnX;
        this.y = spawnY;
        this.vx = 0.0;
        this.vy = 0.0;
        this.hp = maxHp;
        this.active = true;
        this.rewardClaimed = false;
        this.aiState = AIState.PATROL;
        this.stateTimer = 0.0;
        this.hitFlashTimer = 0.0;
        this.knockbackLockTimer = 0.0;
        this.lastHitByPlayerAttackId = -1;
        this.lastHitWasSkill = false;
        this.activeAttackHitbox = null;
        this.playerHitThisAttack = false;
        this.pendingProjectiles.clear();
    }

    protected void renderHealthBarAndTelegraph(Graphics2D g2, Camera camera) {
        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);

        if (aiState == AIState.TELEGRAPH) {
            g2.setFont(new Font("Consolas", Font.BOLD, 16));
            g2.setColor(new Color(250, 204, 21));
            g2.drawString("!", sx + sw / 2 - 4, sy - 16);
        }

        if (hp < maxHp || aiState != AIState.PATROL) {
            int barW = Math.max(40, sw + 8);
            int barX = sx + (sw - barW) / 2;
            int barY = sy - 11;
            double ratio = Math.max(0.0, Math.min(1.0, (double) hp / maxHp));

            g2.setColor(new Color(15, 23, 42, 220));
            g2.fillRect(barX, barY, barW, 5);
            g2.setColor(new Color(239, 68, 68));
            g2.fillRect(barX, barY, (int) Math.round(barW * ratio), 5);
            g2.setColor(new Color(100, 116, 139));
            g2.drawRect(barX, barY, barW - 1, 4);
        }
    }

    public boolean claimRewardIfDead() {
        if (!isAlive() && !rewardClaimed) {
            rewardClaimed = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean isAlive() { return hp > 0 && active; }

    @Override
    public int getHp() { return hp; }

    @Override
    public int getMaxHp() { return maxHp; }

    public boolean wasLastHitBySkill() { return lastHitWasSkill; }
    public void setLastHitWasSkill(boolean lastHitWasSkill) { this.lastHitWasSkill = lastHitWasSkill; }

    public int getSkillPointReward() { return skillPointReward; }
    public AIState getAiState() { return aiState; }
    public Rectangle2D.Double getActiveAttackHitbox() { return activeAttackHitbox; }
    public int getActiveAttackDamage() { return activeAttackDamage; }
    public double getActiveAttackKnockback() { return activeAttackKnockback; }
}