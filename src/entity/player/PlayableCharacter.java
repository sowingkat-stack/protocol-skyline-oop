package entity.player;

import core.Camera;
import core.Difficulty;
import core.GameAction;
import core.InputHandler;
import core.SoundManager;
import core.SoundManager.Sfx;
import entity.Damageable;
import entity.Entity;
import entity.combat.Projectile;
import entity.enemy.Enemy;
import world.MovingPlatform;
import world.Platform;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

public abstract class PlayableCharacter extends Entity implements Damageable {

    // Fisika terukur & presisi (pacing lebih taktis & mudah dikendalikan)
    public static final double GRAVITY = 1480.0;
    public static final double MAX_FALL_SPEED = 900.0;
    public static final double JUMP_VELOCITY = -620.0;
    public static final double DOUBLE_JUMP_VELOCITY = -530.0;
    public static final double SPEED_SCALE = 76.0;

    private static final double GROUND_ACCEL = 3100.0;
    private static final double GROUND_DECEL = 3600.0;
    private static final double AIR_ACCEL = 2250.0;
    private static final double AIR_DECEL = 1150.0;

    private static final double COYOTE_TIME = 0.11;
    private static final double INPUT_BUFFER_TIME = 0.13;

    // Combat Dodge: responsif + Combat Evasion vs serangan musuh (TIDAK kebal LaserTrap!)
    public static final double DODGE_STAMINA_COST = 20.0;
    public static final double DODGE_DURATION = 0.26;
    public static final double DODGE_EVASION_WINDOW = 0.23;
    public static final double DODGE_SPEED = 590.0;
    public static final double DODGE_COOLDOWN = 0.20;

    public static final double STAMINA_REGEN_RATE = 42.0;
    public static final double STAMINA_REGEN_DELAY = 0.36;

    public static final double HEAL_LOCK_DURATION = 0.55;
    public static final double RESPAWN_IFRAME_DURATION = 1.20;
    public static final double HIT_FLASH_DURATION = 0.14;
    public static final double COUNTER_BUFF_DURATION = 2.40;

    public static final int MAX_ENERGY = 100;
    public static final int MAX_UPGRADE_LEVEL = 5;
    public static final int MAX_REPAIR_KIT_CAP = 6;

    private static final int[] STAT_UPGRADE_COSTS = { 40, 80, 130, 200, 300 };
    private static final int[] KIT_UPGRADE_COSTS = { 100, 200 };

    private final int baseMaxHp;
    private final int baseAttackDamage;
    private final double baseMoveSpeed;

    private int maxHp;
    private int hp;
    private double maxStamina;
    private double stamina;
    private double staminaRegenTimer = 0.0;
    private int energy;

    private int skillPoints = 0;
    private int hpUpgradeLv = 0;
    private int atkUpgradeLv = 0;
    private int maxRepairKits = 4;
    private int repairKitCount = 4;

    private double coyoteTimer = 0.0;
    private double jumpBufferTimer = 0.0;
    private double dodgeBufferTimer = 0.0;
    private double attackBufferTimer = 0.0;
    private double skillBufferTimer = 0.0;
    private boolean bufferedAimUp = false;
    private boolean jumpHeld = false;
    protected boolean moveInputLeft = false;
    protected boolean moveInputRight = false;

    private int airJumpsRemaining = 1;
    private double doubleJumpFxTimer = 0.0;

    // Timer Proteksi & Perfect Dodge
    protected double respawnIFrameTimer = 0.0;
    protected double hitFlashTimer = 0.0;
    protected double knockbackLockTimer = 0.0;

    protected double dodgeTimer = 0.0;
    protected double combatEvasionTimer = 0.0;
    protected double dodgeCooldownTimer = 0.0;
    private boolean perfectDodgeTriggeredThisRoll = false;
    private double counterBuffTimer = 0.0;
    private double perfectDodgeFlashTimer = 0.0;

    protected double attackLockTimer = 0.0;
    protected double attackCooldownTimer = 0.0;

    protected double healLockTimer = 0.0;
    protected boolean healPending = false;

    protected double shieldTimer = 0.0;
    protected double phaseDashTimer = 0.0;

    protected Rectangle2D.Double activeMeleeHitbox = null;
    protected double meleeHitboxTimer = 0.0;
    protected double meleeHitboxMaxDuration = 0.14;
    protected double meleeOffsetX = 0.0;
    protected double meleeOffsetY = 0.0;
    protected double meleeWidth = 0.0;
    protected double meleeHeight = 0.0;
    protected int activeMeleeDamage = 0;
    protected double activeMeleeKnockback = 0.0;
    protected int activeMeleeEnergyGain = 0;
    protected int currentAttackId = 0;
    protected boolean activeMeleeIsAntiAir = false;
    protected boolean activeMeleeIsSkill = false;
    protected Color activeSlashColor = new Color(45, 212, 191);

    private final List<Projectile> pendingProjectiles = new ArrayList<>();
    private double pendingShakeIntensity = 0.0;
    private double pendingShakeDuration = 0.0;

    private final double[] ghostX = new double[6];
    private final double[] ghostY = new double[6];
    private final double[] ghostAlpha = new double[6];
    private int ghostWriteIdx = 0;
    private double ghostSampleTimer = 0.0;

    private Difficulty difficulty = Difficulty.VERY_EASY;
    private Platform standingPlatform = null;
    private double lastSafeX;
    private double lastSafeY;
    private boolean fellIntoPit = false;

    public PlayableCharacter(double x, double y, int baseMaxHp, double maxStamina,
                             double baseMoveSpeed, int baseAttackDamage) {
        super(x, y, 36, 56);
        this.baseMaxHp = baseMaxHp;
        this.baseAttackDamage = baseAttackDamage;
        this.baseMoveSpeed = baseMoveSpeed;

        this.maxHp = baseMaxHp;
        this.hp = maxHp;
        this.maxStamina = maxStamina;
        this.stamina = maxStamina;
        this.energy = MAX_ENERGY;

        this.lastSafeX = x;
        this.lastSafeY = y;
    }

    public abstract String getUnitName();
    public abstract String getRoleName();
    public abstract String getSkillName();
    public abstract int getSkillEnergyCost();
    protected abstract void performBasicAttack(boolean aimUp);
    protected abstract void useActiveSkill(boolean aimUp);
    protected abstract Color getPrimaryColor();
    protected abstract Color getVisorColor();

    public int computeMeleeDamageForTarget(Enemy target, boolean[] critOut) {
        if (critOut != null && critOut.length > 0) {
            critOut[0] = false;
        }
        return activeMeleeDamage;
    }

    public boolean onSkillKillReward() {
        return false;
    }

    @Override
    public void update(double dt) {
        updateTimers(dt);
    }

    public void update(double dt, InputHandler input, List<Platform> platforms, double mapWidth, double pitKillY) {
        updateTimers(dt);

        if (!isAlive()) {
            return;
        }

        if (grounded && standingPlatform != null && standingPlatform.isSolid()) {
            x += standingPlatform.getDeltaX();
            y += standingPlatform.getDeltaY();
        }

        handleInput(dt, input);
        resolvePhysicsAndCollisions(dt, platforms, mapWidth);

        if (grounded) {
            coyoteTimer = COYOTE_TIME;
            airJumpsRemaining = 1;
        }

        if (activeMeleeHitbox != null && meleeHitboxTimer > 0.0) {
            activeMeleeHitbox.setRect(x + meleeOffsetX, y + meleeOffsetY, meleeWidth, meleeHeight);
        }

        updateAfterimages(dt);

        if (grounded && standingPlatform != null && !(standingPlatform instanceof MovingPlatform)) {
            double cx = getCenterX();
            if (cx >= standingPlatform.getX() + 12 && cx <= standingPlatform.getX() + standingPlatform.getWidth() - 12) {
                lastSafeX = x;
                lastSafeY = standingPlatform.getY() - height;
            }
        }

        if (y > pitKillY) {
            fellIntoPit = true;
            hp = 0;
        }
    }

    private void updateTimers(double dt) {
        if (coyoteTimer > 0.0) coyoteTimer = Math.max(0.0, coyoteTimer - dt);
        if (jumpBufferTimer > 0.0) jumpBufferTimer = Math.max(0.0, jumpBufferTimer - dt);
        if (dodgeBufferTimer > 0.0) dodgeBufferTimer = Math.max(0.0, dodgeBufferTimer - dt);
        if (attackBufferTimer > 0.0) attackBufferTimer = Math.max(0.0, attackBufferTimer - dt);
        if (skillBufferTimer > 0.0) skillBufferTimer = Math.max(0.0, skillBufferTimer - dt);
        if (doubleJumpFxTimer > 0.0) doubleJumpFxTimer = Math.max(0.0, doubleJumpFxTimer - dt);

        if (respawnIFrameTimer > 0.0) respawnIFrameTimer = Math.max(0.0, respawnIFrameTimer - dt);
        if (hitFlashTimer > 0.0) hitFlashTimer = Math.max(0.0, hitFlashTimer - dt);
        if (knockbackLockTimer > 0.0) knockbackLockTimer = Math.max(0.0, knockbackLockTimer - dt);
        if (dodgeTimer > 0.0) dodgeTimer = Math.max(0.0, dodgeTimer - dt);
        if (combatEvasionTimer > 0.0) combatEvasionTimer = Math.max(0.0, combatEvasionTimer - dt);
        if (dodgeCooldownTimer > 0.0) dodgeCooldownTimer = Math.max(0.0, dodgeCooldownTimer - dt);
        if (counterBuffTimer > 0.0) counterBuffTimer = Math.max(0.0, counterBuffTimer - dt);
        if (perfectDodgeFlashTimer > 0.0) perfectDodgeFlashTimer = Math.max(0.0, perfectDodgeFlashTimer - dt);
        if (attackLockTimer > 0.0) attackLockTimer = Math.max(0.0, attackLockTimer - dt);
        if (attackCooldownTimer > 0.0) attackCooldownTimer = Math.max(0.0, attackCooldownTimer - dt);
        if (shieldTimer > 0.0) shieldTimer = Math.max(0.0, shieldTimer - dt);

        if (phaseDashTimer > 0.0) {
            phaseDashTimer = Math.max(0.0, phaseDashTimer - dt);
            if (phaseDashTimer <= 0.0) {
                vx *= 0.25;
                vy *= 0.30;
            }
        }

        if (meleeHitboxTimer > 0.0) {
            meleeHitboxTimer -= dt;
            if (meleeHitboxTimer <= 0.0) {
                meleeHitboxTimer = 0.0;
                activeMeleeHitbox = null;
                activeMeleeIsSkill = false;
            }
        }

        if (healLockTimer > 0.0) {
            healLockTimer -= dt;
            if (healLockTimer <= 0.0) {
                healLockTimer = 0.0;
                if (healPending && isAlive()) {
                    int healAmount = (int) Math.round(maxHp * 0.55);
                    hp = Math.min(maxHp, hp + healAmount);
                    healPending = false;
                    SoundManager.getInstance().play(Sfx.HEAL_COMPLETE);
                }
            }
        }

        if (staminaRegenTimer > 0.0) {
            staminaRegenTimer = Math.max(0.0, staminaRegenTimer - dt);
        } else if (stamina < maxStamina && dodgeTimer <= 0.0) {
            stamina = Math.min(maxStamina, stamina + STAMINA_REGEN_RATE * dt);
        }
    }

    private void updateAfterimages(double dt) {
        for (int i = 0; i < ghostAlpha.length; i++) {
            if (ghostAlpha[i] > 0.0) {
                ghostAlpha[i] = Math.max(0.0, ghostAlpha[i] - dt * 4.2);
            }
        }
        if (dodgeTimer > 0.0 || phaseDashTimer > 0.0) {
            ghostSampleTimer -= dt;
            if (ghostSampleTimer <= 0.0) {
                ghostX[ghostWriteIdx] = x;
                ghostY[ghostWriteIdx] = y;
                ghostAlpha[ghostWriteIdx] = phaseDashTimer > 0.0 ? 0.85 : 0.56;
                ghostWriteIdx = (ghostWriteIdx + 1) % ghostAlpha.length;
                ghostSampleTimer = 0.032;
            }
        } else {
            ghostSampleTimer = 0.0;
        }
    }

    private void handleInput(double dt, InputHandler input) {
        if (input == null) {
            return;
        }

        moveInputLeft = input.isActionDown(GameAction.MOVE_LEFT);
        moveInputRight = input.isActionDown(GameAction.MOVE_RIGHT);
        boolean aimUp = input.isActionDown(GameAction.AIM_UP);
        jumpHeld = input.isActionDown(GameAction.JUMP);

        if (input.isActionJustPressed(GameAction.JUMP)) {
            jumpBufferTimer = INPUT_BUFFER_TIME;
        }
        if (input.isActionJustPressed(GameAction.DODGE)) {
            dodgeBufferTimer = INPUT_BUFFER_TIME;
        }
        if (input.isActionJustPressed(GameAction.ATTACK)) {
            attackBufferTimer = INPUT_BUFFER_TIME;
            bufferedAimUp = aimUp;
        }
        if (input.isActionJustPressed(GameAction.SKILL)) {
            skillBufferTimer = INPUT_BUFFER_TIME;
            bufferedAimUp = aimUp;
        }
        boolean healPressed = input.isActionJustPressed(GameAction.HEAL);

        if (phaseDashTimer > 0.0) {
            return;
        }

        // 1. Combat Dodge (prioritas tertinggi: Dodge-Cancel + Combat Evasion vs serangan musuh)
        if (dodgeBufferTimer > 0.0 && canDodge()) {
            dodgeBufferTimer = 0.0;
            if (moveInputLeft && !moveInputRight) facingRight = false;
            else if (moveInputRight && !moveInputLeft) facingRight = true;
            startDodgeRoll();
            return;
        }

        if (dodgeTimer > 0.0) {
            return;
        }

        if (knockbackLockTimer > 0.0) {
            vx *= Math.pow(0.20, dt);
            return;
        }

        // 2. Repair Kit
        if (healPressed && canUseRepairKit()) {
            useRepairKit();
        }

        // 3. Basic Attack
        if (attackBufferTimer > 0.0 && canAttack()) {
            attackBufferTimer = 0.0;
            if (moveInputLeft && !moveInputRight) facingRight = false;
            else if (moveInputRight && !moveInputLeft) facingRight = true;
            performBasicAttack(aimUp || bufferedAimUp);
        }

        // 4. Active Skill
        if (skillBufferTimer > 0.0 && canUseSkill()) {
            skillBufferTimer = 0.0;
            if (moveInputLeft && !moveInputRight) facingRight = false;
            else if (moveInputRight && !moveInputLeft) facingRight = true;
            useActiveSkill(aimUp || bufferedAimUp);
            if (phaseDashTimer > 0.0) {
                return;
            }
        }

        // 5. Gerak Horizontal Halus
        double maxSpeed = baseMoveSpeed * SPEED_SCALE;
        if (healLockTimer > 0.0) {
            maxSpeed *= 0.50;
        } else if (attackLockTimer > 0.0) {
            maxSpeed *= grounded ? 0.38 : 0.85;
        }

        double targetVx = 0.0;
        if (moveInputLeft && !moveInputRight) {
            targetVx = -maxSpeed;
            if (attackLockTimer <= 0.0) facingRight = false;
        } else if (moveInputRight && !moveInputLeft) {
            targetVx = maxSpeed;
            if (attackLockTimer <= 0.0) facingRight = true;
        }

        double accel = (targetVx != 0.0)
            ? (grounded ? GROUND_ACCEL : AIR_ACCEL)
            : (grounded ? GROUND_DECEL : AIR_DECEL);
        vx = moveTowards(vx, targetVx, accel * dt);

        // 6. Lompat & Jet Double Jump
        if (jumpBufferTimer > 0.0 && healLockTimer <= 0.0) {
            if (grounded || coyoteTimer > 0.0) {
                vy = JUMP_VELOCITY;
                grounded = false;
                standingPlatform = null;
                coyoteTimer = 0.0;
                jumpBufferTimer = 0.0;
                SoundManager.getInstance().play(Sfx.JUMP, 0.8f);
            } else if (airJumpsRemaining > 0) {
                vy = DOUBLE_JUMP_VELOCITY;
                airJumpsRemaining--;
                jumpBufferTimer = 0.0;
                doubleJumpFxTimer = 0.18;
                SoundManager.getInstance().play(Sfx.DOUBLE_JUMP, 0.9f);
            }
        }
    }

    private double moveTowards(double current, double target, double maxDelta) {
        if (Math.abs(target - current) <= maxDelta) {
            return target;
        }
        return current + Math.signum(target - current) * maxDelta;
    }

    private void resolvePhysicsAndCollisions(double dt, List<Platform> platforms, double mapWidth) {
        x += vx * dt;

        if (x < 0.0) {
            x = 0.0;
            vx = 0.0;
        } else if (x + width > mapWidth) {
            x = mapWidth - width;
            vx = 0.0;
        }

        Rectangle2D.Double boundsX = getBounds();
        for (Platform p : platforms) {
            if (!p.isSolid() || p.isOneWay()) continue;
            Rectangle2D.Double pb = p.getBounds();
            if (boundsX.intersects(pb)) {
                if (vx > 0.0) {
                    x = pb.x - width;
                    vx = 0.0;
                } else if (vx < 0.0) {
                    x = pb.x + pb.width;
                    vx = 0.0;
                } else {
                    double overlapLeft = (x + width) - pb.x;
                    double overlapRight = (pb.x + pb.width) - x;
                    if (overlapLeft < overlapRight) {
                        x = pb.x - width;
                    } else {
                        x = pb.x + pb.width;
                    }
                }
                boundsX = getBounds();
            }
        }

        if (phaseDashTimer > 0.0) {
            // Pertahankan vy Phantom Execution
        } else if (dodgeTimer > 0.0) {
            vy = 0.0;
        } else {
            double effectiveGravity = (vy < 0.0 && !jumpHeld) ? (GRAVITY * 1.90) : GRAVITY;
            if (!grounded && attackLockTimer > 0.0 && vy > 80.0) {
                effectiveGravity *= 0.35;
                vy = Math.min(vy, 110.0);
            }
            vy = Math.min(MAX_FALL_SPEED, vy + effectiveGravity * dt);
        }

        double prevBottom = y + height;
        y += vy * dt;
        grounded = false;
        standingPlatform = null;

        Rectangle2D.Double boundsY = getBounds();
        for (Platform p : platforms) {
            if (!p.isSolid()) continue;
            Rectangle2D.Double pb = p.getBounds();
            if (boundsY.intersects(pb)) {
                if (p.isOneWay()) {
                    if (vy >= 0.0 && prevBottom <= pb.y + 4.0) {
                        y = pb.y - height;
                        vy = 0.0;
                        grounded = true;
                        standingPlatform = p;
                        boundsY = getBounds();
                    }
                    continue;
                }
                if (vy >= 0.0) {
                    y = pb.y - height;
                    vy = 0.0;
                    grounded = true;
                    standingPlatform = p;
                } else {
                    y = pb.y + pb.height;
                    vy = 0.0;
                }
                boundsY = getBounds();
            }
        }
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = (difficulty != null) ? difficulty : Difficulty.VERY_EASY;
    }

    private void startDodgeRoll() {
        consumeStamina(DODGE_STAMINA_COST);
        dodgeTimer = DODGE_DURATION;
        combatEvasionTimer = DODGE_EVASION_WINDOW * difficulty.getEvasionWindowScale();
        dodgeCooldownTimer = DODGE_COOLDOWN;
        perfectDodgeTriggeredThisRoll = false;

        attackLockTimer = 0.0;
        meleeHitboxTimer = 0.0;
        activeMeleeHitbox = null;
        activeMeleeIsSkill = false;
        knockbackLockTimer = 0.0;
        if (healLockTimer > 0.0) {
            healLockTimer = 0.0;
            healPending = false;
        }

        vx = facingRight ? DODGE_SPEED : -DODGE_SPEED;
        vy = 0.0;
        SoundManager.getInstance().play(Sfx.DODGE, 0.85f);
    }

    /**
     * Menghindari serangan musuh tepat saat Combat Evasion aktif memicu PERFECT DODGE:
     * +18 Stamina, +15 Energy, dan Counter Buff (+30% damage serangan berikutnya).
     */
    public boolean triggerPerfectDodge() {
        if (!isCombatEvading()) {
            return false;
        }
        if (!perfectDodgeTriggeredThisRoll) {
            perfectDodgeTriggeredThisRoll = true;
            addStamina(18.0);
            addEnergy(15);
            counterBuffTimer = COUNTER_BUFF_DURATION;
            perfectDodgeFlashTimer = 0.24;
            SoundManager.getInstance().play(Sfx.SHIELD_ACTIVATE, 0.72f);
            return true;
        }
        return false;
    }

    public boolean hasCounterBuff() {
        return counterBuffTimer > 0.0;
    }

    public boolean consumeCounterBuff() {
        if (counterBuffTimer > 0.0) {
            counterBuffTimer = 0.0;
            return true;
        }
        return false;
    }

    /**
     * Aktif hanya untuk menghindari serangan/proyektil musuh; TIDAK berlaku untuk LaserTrap.
     */
    public boolean isCombatEvading() {
        return combatEvasionTimer > 0.0;
    }

    protected void triggerMeleeAttack(double reachWidth, double reachHeight, double duration,
                                      double lockDuration, double cooldown, int damage,
                                      double knockback, int energyGain, Color slashColor,
                                      boolean antiAir, double forwardLunge) {
        currentAttackId++;
        this.meleeWidth = reachWidth;
        this.meleeHeight = reachHeight;
        this.activeMeleeIsAntiAir = antiAir;
        this.activeMeleeIsSkill = false;

        if (antiAir) {
            this.meleeOffsetX = facingRight ? -8.0 : (width - reachWidth + 8.0);
            this.meleeOffsetY = -reachHeight + 24.0;
        } else {
            this.meleeOffsetX = facingRight ? (width - 6.0) : (-reachWidth + 6.0);
            this.meleeOffsetY = (height - reachHeight) * 0.42;
        }

        this.activeMeleeHitbox = new Rectangle2D.Double(x + meleeOffsetX, y + meleeOffsetY, reachWidth, reachHeight);
        this.meleeHitboxTimer = duration;
        this.meleeHitboxMaxDuration = duration;
        this.attackLockTimer = lockDuration;
        this.attackCooldownTimer = cooldown;
        this.activeMeleeDamage = damage;
        this.activeMeleeKnockback = knockback;
        this.activeMeleeEnergyGain = energyGain;
        this.activeSlashColor = slashColor;

        if (grounded && !antiAir && forwardLunge > 0.0) {
            vx = facingRight ? forwardLunge : -forwardLunge;
        } else if (!grounded && vy > 0.0) {
            vy = Math.min(vy, 60.0);
        }
    }

    protected void triggerPhaseExecution(double duration, double dashVx, double dashVy, int damage, double knockback) {
        currentAttackId++;
        this.phaseDashTimer = duration;
        this.vx = dashVx;
        this.vy = dashVy;
        this.grounded = false;
        this.standingPlatform = null;
        this.meleeWidth = width + 44;
        this.meleeHeight = height + 18;
        this.meleeOffsetX = -22;
        this.meleeOffsetY = -9;
        this.activeMeleeIsAntiAir = dashVy < -10.0;
        this.activeMeleeIsSkill = true;
        this.activeMeleeHitbox = new Rectangle2D.Double(x + meleeOffsetX, y + meleeOffsetY, meleeWidth, meleeHeight);
        this.meleeHitboxTimer = duration;
        this.meleeHitboxMaxDuration = duration;
        this.activeMeleeDamage = damage;
        this.activeMeleeKnockback = knockback;
        this.activeMeleeEnergyGain = 0;
        this.activeSlashColor = new Color(244, 114, 182);
        requestCameraShake(5.5, 0.16);
        SoundManager.getInstance().play(Sfx.PHASE_DASH);
    }

    protected void spawnProjectile(Projectile projectile) {
        pendingProjectiles.add(projectile);
    }

    protected void requestCameraShake(double intensity, double duration) {
        this.pendingShakeIntensity = Math.max(this.pendingShakeIntensity, intensity);
        this.pendingShakeDuration = Math.max(this.pendingShakeDuration, duration);
    }

    public List<Projectile> drainPendingProjectiles() {
        if (pendingProjectiles.isEmpty()) {
            return List.of();
        }
        List<Projectile> drained = new ArrayList<>(pendingProjectiles);
        pendingProjectiles.clear();
        return drained;
    }

    public double[] consumePendingCameraShake() {
        if (pendingShakeDuration <= 0.0) {
            return null;
        }
        double[] res = { pendingShakeIntensity, pendingShakeDuration };
        pendingShakeIntensity = 0.0;
        pendingShakeDuration = 0.0;
        return res;
    }

    public boolean canDodge() {
        return dodgeTimer <= 0.0
            && dodgeCooldownTimer <= 0.0
            && phaseDashTimer <= 0.0
            && stamina >= DODGE_STAMINA_COST;
    }

    public boolean canAttack() {
        return attackCooldownTimer <= 0.0
            && dodgeTimer <= 0.0
            && healLockTimer <= 0.0
            && phaseDashTimer <= 0.0;
    }

    public boolean canUseSkill() {
        return dodgeTimer <= 0.0
            && healLockTimer <= 0.0
            && phaseDashTimer <= 0.0;
    }

    public boolean canUseRepairKit() {
        return repairKitCount > 0
            && hp < maxHp
            && healLockTimer <= 0.0
            && dodgeTimer <= 0.0
            && attackLockTimer <= 0.0
            && phaseDashTimer <= 0.0;
    }

    public boolean useRepairKit() {
        if (!canUseRepairKit()) {
            return false;
        }
        repairKitCount--;
        healLockTimer = HEAL_LOCK_DURATION;
        healPending = true;
        SoundManager.getInstance().play(Sfx.HEAL_START, 0.8f);
        return true;
    }

    @Override
    public void takeDamage(int amount, double knockbackX) {
        if (!isAlive() || amount <= 0 || isInvincible()) {
            return;
        }

        int finalDamage = amount;
        if (shieldTimer > 0.0) {
            finalDamage = Math.max(1, (int) Math.round(amount * 0.30));
        } else if (phaseDashTimer > 0.0) {
            // Hyper-armor 50% selama melesat Phantom Execution
            finalDamage = Math.max(1, (int) Math.round(amount * 0.50));
        }

        hp = Math.max(0, hp - finalDamage);
        hitFlashTimer = HIT_FLASH_DURATION;
        SoundManager.getInstance().play(Sfx.HIT_PLAYER);

        if (phaseDashTimer <= 0.0) {
            dodgeTimer = 0.0;
            combatEvasionTimer = 0.0;
            knockbackLockTimer = 0.09;
            vx = knockbackX;
            vy = Math.min(vy, -135.0);
            grounded = false;
            standingPlatform = null;
        }
    }

    /**
     * Damage khusus jebakan lingkungan (LaserTrap): TIDAK bisa dihindari dengan Dodge/Dash,
     * hanya kebal saat proteksi respawn.
     */
    public int takeHazardDamage(int amount, double knockbackX) {
        if (!isAlive() || amount <= 0 || isRespawnProtected()) {
            return 0;
        }
        int hpBefore = hp;
        int finalDamage = (shieldTimer > 0.0)
            ? Math.max(1, (int) Math.round(amount * 0.55))
            : amount;

        hp = Math.max(0, hp - finalDamage);
        hitFlashTimer = HIT_FLASH_DURATION;
        SoundManager.getInstance().play(Sfx.HIT_PLAYER);

        dodgeTimer = 0.0;
        combatEvasionTimer = 0.0;
        phaseDashTimer = 0.0;
        knockbackLockTimer = 0.14;
        vx = knockbackX;
        vy = Math.min(vy, -165.0);
        grounded = false;
        standingPlatform = null;

        return hpBefore - hp;
    }

    @Override
    public boolean isAlive() { return hp > 0; }

    @Override
    public int getHp() { return hp; }

    @Override
    public int getMaxHp() { return maxHp; }

    public boolean isInvincible() {
        return respawnIFrameTimer > 0.0;
    }

    public boolean isRespawnProtected() { return respawnIFrameTimer > 0.0; }

    public boolean consumeStamina(double amount) {
        if (amount <= 0.0) return true;
        if (stamina < amount) return false;
        stamina = Math.max(0.0, stamina - amount);
        staminaRegenTimer = STAMINA_REGEN_DELAY;
        return true;
    }

    public void addStamina(double amount) {
        if (amount > 0.0) {
            stamina = Math.min(maxStamina, stamina + amount);
        }
    }

    public boolean consumeEnergy(int amount) {
        if (amount <= 0) return true;
        if (energy < amount) return false;
        energy = Math.max(0, energy - amount);
        return true;
    }

    public void addEnergy(int amount) {
        if (amount > 0) {
            energy = Math.min(MAX_ENERGY, energy + amount);
        }
    }

    public void addSkillPoints(int amount) {
        if (amount > 0) {
            skillPoints += amount;
        }
    }

    public int dropAllSkillPoints() {
        int dropped = skillPoints;
        skillPoints = 0;
        return dropped;
    }

    public int getNextHpUpgradeCost() {
        return hpUpgradeLv < MAX_UPGRADE_LEVEL ? STAT_UPGRADE_COSTS[hpUpgradeLv] : -1;
    }

    public int getNextAtkUpgradeCost() {
        return atkUpgradeLv < MAX_UPGRADE_LEVEL ? STAT_UPGRADE_COSTS[atkUpgradeLv] : -1;
    }

    public int getNextKitUpgradeCost() {
        int idx = maxRepairKits - 4;
        return (maxRepairKits < MAX_REPAIR_KIT_CAP && idx >= 0 && idx < KIT_UPGRADE_COSTS.length)
            ? KIT_UPGRADE_COSTS[idx] : -1;
    }

    public boolean upgradeMaxHp() {
        int cost = getNextHpUpgradeCost();
        if (cost < 0 || skillPoints < cost) return false;
        skillPoints -= cost;
        hpUpgradeLv++;
        maxHp = baseMaxHp + (hpUpgradeLv * 30);
        hp = Math.min(maxHp, hp + 30);
        return true;
    }

    public boolean upgradeAttackDamage() {
        int cost = getNextAtkUpgradeCost();
        if (cost < 0 || skillPoints < cost) return false;
        skillPoints -= cost;
        atkUpgradeLv++;
        return true;
    }

    public boolean upgradeRepairKitCap() {
        int cost = getNextKitUpgradeCost();
        if (cost < 0 || skillPoints < cost) return false;
        skillPoints -= cost;
        maxRepairKits++;
        repairKitCount = maxRepairKits;
        return true;
    }

    public void refillAtCheckpoint() {
        hp = maxHp;
        stamina = maxStamina;
        energy = MAX_ENERGY;
        repairKitCount = maxRepairKits;
        healLockTimer = 0.0;
        healPending = false;
        fellIntoPit = false;
    }

    public void respawnAt(double spawnX, double spawnY) {
        this.x = spawnX;
        this.y = spawnY;
        this.vx = 0.0;
        this.vy = 0.0;
        this.lastSafeX = spawnX;
        this.lastSafeY = spawnY;
        this.respawnIFrameTimer = RESPAWN_IFRAME_DURATION;
        this.hitFlashTimer = 0.0;
        this.knockbackLockTimer = 0.0;
        this.dodgeTimer = 0.0;
        this.combatEvasionTimer = 0.0;
        this.dodgeCooldownTimer = 0.0;
        this.counterBuffTimer = 0.0;
        this.perfectDodgeFlashTimer = 0.0;
        this.attackLockTimer = 0.0;
        this.attackCooldownTimer = 0.0;
        this.shieldTimer = 0.0;
        this.phaseDashTimer = 0.0;
        this.activeMeleeHitbox = null;
        this.meleeHitboxTimer = 0.0;
        this.activeMeleeIsSkill = false;
        this.airJumpsRemaining = 1;
        this.coyoteTimer = 0.0;
        this.jumpBufferTimer = 0.0;
        this.dodgeBufferTimer = 0.0;
        this.attackBufferTimer = 0.0;
        this.skillBufferTimer = 0.0;
        this.pendingProjectiles.clear();
        refillAtCheckpoint();
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        Color trailColor = phaseDashTimer > 0.0 ? getVisorColor()
                         : (combatEvasionTimer > 0.0 ? new Color(45, 212, 191) : getPrimaryColor());
        for (int i = 0; i < ghostAlpha.length; i++) {
            if (ghostAlpha[i] > 0.02) {
                int gx = camera.worldToScreenX(ghostX[i]);
                int gy = camera.worldToScreenY(ghostY[i]);
                int alpha = (int) (ghostAlpha[i] * 185);
                g2.setColor(new Color(trailColor.getRed(), trailColor.getGreen(), trailColor.getBlue(), alpha));
                g2.fillRect(gx + 3, gy + 4, sw - 6, sh - 6);
            }
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);

        int drawY = sy;
        int drawH = sh;
        if (dodgeTimer > 0.0) {
            drawH = (int) (sh * 0.70);
            drawY = sy + (sh - drawH);
        }

        // Cincin kilatan cyan saat PERFECT DODGE terpicu
        if (perfectDodgeFlashTimer > 0.0) {
            double r = 1.0 - (perfectDodgeFlashTimer / 0.24);
            int pad = (int) (6 + 22 * r);
            int alpha = (int) (220 * (1.0 - r));
            g2.setColor(new Color(45, 212, 191, Math.max(0, alpha)));
            g2.drawOval(sx - pad, drawY - pad, sw + pad * 2, drawH + pad * 2);
        }

        // Aura tipis kuning-cyan saat COUNTER READY (+30% damage)
        if (counterBuffTimer > 0.0) {
            g2.setColor(new Color(250, 204, 21, 55));
            g2.fillRect(sx - 4, drawY - 4, sw + 8, drawH + 8);
            g2.setColor(new Color(250, 204, 21, 175));
            g2.drawRect(sx - 4, drawY - 4, sw + 8, drawH + 8);
        }

        if (doubleJumpFxTimer > 0.0) {
            int fxAlpha = (int) Math.min(255, 255 * (doubleJumpFxTimer / 0.18));
            g2.setColor(new Color(56, 189, 248, fxAlpha));
            g2.fillRect(sx - 4, sy + sh - 2, sw + 8, 6);
            g2.setColor(new Color(224, 242, 254, fxAlpha));
            g2.fillRect(sx + 6, sy + sh + 4, sw - 12, 8);
        }

        if (respawnIFrameTimer > 0.0) {
            int auraAlpha = (int) (55 + 45 * (respawnIFrameTimer / RESPAWN_IFRAME_DURATION));
            g2.setColor(new Color(45, 212, 191, auraAlpha));
            g2.fillRect(sx - 6, drawY - 6, sw + 12, drawH + 12);
            g2.setColor(new Color(94, 234, 212, Math.min(220, auraAlpha + 90)));
            g2.drawRect(sx - 6, drawY - 6, sw + 12, drawH + 12);
        }

        Color baseColor = combatEvasionTimer > 0.0 ? new Color(15, 118, 110)
                        : (dodgeTimer > 0.0 ? new Color(71, 85, 105)
                        : (phaseDashTimer > 0.0 ? getVisorColor() : getPrimaryColor()));
        Color darkArmor = new Color(15, 23, 42);
        Color accentSteel = new Color(51, 65, 85);

        int headH = Math.min(16, drawH / 3);
        int legH = Math.max(8, drawH / 4);
        int torsoH = drawH - headH - legH;

        g2.setColor(darkArmor);
        g2.fillRect(sx + 4, drawY + headH + torsoH, 10, legH);
        g2.fillRect(sx + sw - 14, drawY + headH + torsoH, 10, legH);

        g2.setColor(baseColor);
        g2.fillRect(sx + 2, drawY + headH, sw - 4, torsoH);
        g2.setColor(darkArmor);
        g2.fillRect(sx + 7, drawY + headH + 4, sw - 14, Math.max(6, torsoH - 8));

        g2.setColor(accentSteel);
        g2.fillRect(sx, drawY + headH, 6, 10);
        g2.fillRect(sx + sw - 6, drawY + headH, 6, 10);

        g2.setColor(baseColor);
        g2.fillRect(sx + 5, drawY, sw - 10, headH);

        g2.setColor(combatEvasionTimer > 0.0 ? new Color(153, 246, 228) : getVisorColor());
        int visorX = facingRight ? (sx + sw - 16) : (sx + 6);
        g2.fillRect(visorX, drawY + 5, 10, 5);

        if (hitFlashTimer > 0.0) {
            double flashRatio = hitFlashTimer / HIT_FLASH_DURATION;
            int whiteAlpha = (int) Math.round(235 * flashRatio);
            g2.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, whiteAlpha))));
            g2.fillRect(sx + 5, drawY, sw - 10, headH);
            g2.fillRect(sx, drawY + headH, sw, 10);
            g2.fillRect(sx + 2, drawY + headH, sw - 4, torsoH);
            g2.fillRect(sx + 4, drawY + headH + torsoH, 10, legH);
            g2.fillRect(sx + sw - 14, drawY + headH + torsoH, 10, legH);
        }

        if (shieldTimer > 0.0) {
            g2.setColor(new Color(56, 189, 248, 65));
            g2.fillRect(sx - 10, drawY - 8, sw + 20, drawH + 16);
            g2.setColor(new Color(56, 189, 248));
            g2.drawRect(sx - 10, drawY - 8, sw + 20, drawH + 16);
        }

        if (healLockTimer > 0.0) {
            double progress = 1.0 - (healLockTimer / HEAL_LOCK_DURATION);
            g2.setColor(new Color(16, 185, 129, 70));
            g2.fillRect(sx - 4, sy - 4, sw + 8, sh + 8);
            g2.setColor(new Color(15, 23, 42));
            g2.fillRect(sx - 6, sy - 14, sw + 12, 6);
            g2.setColor(new Color(52, 211, 153));
            g2.fillRect(sx - 6, sy - 14, (int) ((sw + 12) * progress), 6);
        }

        if (activeMeleeHitbox != null && meleeHitboxTimer > 0.0) {
            renderSlashEffect(g2, camera);
        }
    }

    private void renderSlashEffect(Graphics2D g2, Camera camera) {
        int mx = camera.worldToScreenX(activeMeleeHitbox.x);
        int my = camera.worldToScreenY(activeMeleeHitbox.y);
        int mw = (int) Math.round(activeMeleeHitbox.width);
        int mh = (int) Math.round(activeMeleeHitbox.height);
        double ratio = Math.max(0.0, Math.min(1.0, meleeHitboxTimer / Math.max(0.01, meleeHitboxMaxDuration)));

        Stroke prevStroke = g2.getStroke();
        Color outer = new Color(activeSlashColor.getRed(), activeSlashColor.getGreen(), activeSlashColor.getBlue(),
            (int) (200 * ratio));
        Color core = new Color(255, 245, 252, (int) (250 * ratio));

        if (phaseDashTimer > 0.0) {
            g2.setColor(new Color(activeSlashColor.getRed(), activeSlashColor.getGreen(), activeSlashColor.getBlue(),
                (int) (75 * ratio)));
            g2.fillRect(mx, my, mw, mh);

            g2.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(outer);
            g2.drawLine(mx + 4, my + 8, mx + mw - 4, my + mh - 8);
            g2.drawLine(mx + 4, my + mh - 8, mx + mw - 4, my + 8);

            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(core);
            g2.drawLine(mx + 4, my + 8, mx + mw - 4, my + mh - 8);
            g2.drawLine(mx + 4, my + mh - 8, mx + mw - 4, my + 8);
        } else if (activeMeleeIsAntiAir) {
            g2.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(outer);
            g2.drawArc(mx + 4, my + 4, mw - 8, mh + 16, 15, 150);
            g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(core);
            g2.drawArc(mx + 4, my + 4, mw - 8, mh + 16, 20, 140);
        } else {
            int startAngle = facingRight ? -55 : 125;
            g2.setStroke(new BasicStroke(11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(outer);
            g2.drawArc(mx - (facingRight ? mw / 3 : 0), my - 4, mw + mw / 3, mh + 8, startAngle, 110);
            g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(core);
            g2.drawArc(mx - (facingRight ? mw / 3 : 0), my - 4, mw + mw / 3, mh + 8, startAngle + 6, 98);
        }
        g2.setStroke(prevStroke);
    }

    public int getAttackDamage() { return baseAttackDamage + (atkUpgradeLv * 5); }
    public double getStamina() { return stamina; }
    public double getMaxStamina() { return maxStamina; }
    public int getEnergy() { return energy; }
    public int getSkillPoints() { return skillPoints; }
    public int getHpUpgradeLv() { return hpUpgradeLv; }
    public int getAtkUpgradeLv() { return atkUpgradeLv; }
    public int getRepairKitCount() { return repairKitCount; }
    public int getMaxRepairKits() { return maxRepairKits; }
    public double getLastSafeX() { return lastSafeX; }
    public double getLastSafeY() { return lastSafeY; }
    public boolean didFallIntoPit() { return fellIntoPit; }
    public boolean isDodging() { return dodgeTimer > 0.0; }
    public boolean isPhaseDashing() { return phaseDashTimer > 0.0; }
    public boolean isActiveMeleeSkill() { return activeMeleeIsSkill; }
    public boolean isHealing() { return healLockTimer > 0.0; }
    public boolean isShieldActive() { return shieldTimer > 0.0; }
    public double getShieldTimer() { return shieldTimer; }

    public Rectangle2D.Double getActiveMeleeHitbox() { return activeMeleeHitbox; }
    public int getActiveMeleeDamage() { return activeMeleeDamage; }
    public double getActiveMeleeKnockback() { return activeMeleeKnockback; }
    public int getActiveMeleeEnergyGain() { return activeMeleeEnergyGain; }
    public int getCurrentAttackId() { return currentAttackId; }
}