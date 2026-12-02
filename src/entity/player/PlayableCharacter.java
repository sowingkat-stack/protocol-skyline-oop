package entity.player;

import core.Camera;
import core.InputHandler;
import entity.Damageable;
import entity.Entity;
import entity.combat.Projectile;
import world.MovingPlatform;
import world.Platform;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

public abstract class PlayableCharacter extends Entity implements Damageable {

    public static final double GRAVITY = 1550.0;
    public static final double MAX_FALL_SPEED = 980.0;
    public static final double JUMP_VELOCITY = -620.0;
    public static final double SPEED_SCALE = 75.0;

    public static final double DODGE_STAMINA_COST = 30.0;
    public static final double DODGE_DURATION = 0.25;
    public static final double DODGE_SPEED = 560.0;
    public static final double DODGE_COOLDOWN = 0.40;

    public static final double STAMINA_REGEN_RATE = 28.0;
    public static final double STAMINA_REGEN_DELAY = 0.60;

    public static final double HEAL_LOCK_DURATION = 0.80;
    public static final double RESPAWN_IFRAME_DURATION = 1.20;
    public static final double HIT_FLASH_DURATION = 0.14;

    public static final int MAX_ENERGY = 100;
    public static final int MAX_UPGRADE_LEVEL = 5;
    public static final int MAX_REPAIR_KIT_CAP = 5;

    private static final int[] STAT_UPGRADE_COSTS = { 50, 100, 175, 275, 400 };
    private static final int[] KIT_UPGRADE_COSTS = { 150, 300 };

    // Enkapsulasi penuh atribut sensitif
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
    private int maxRepairKits = 3;
    private int repairKitCount = 3;

    // Status Combat & Timer (tanpa post-hit invincibility; kebal hanya saat respawn / dodge / phase dash)
    protected double respawnIFrameTimer = 0.0;
    protected double hitFlashTimer = 0.0;
    protected double knockbackLockTimer = 0.0;

    protected double dodgeTimer = 0.0;
    protected double dodgeCooldownTimer = 0.0;

    protected double attackLockTimer = 0.0;
    protected double attackCooldownTimer = 0.0;

    protected double healLockTimer = 0.0;
    protected boolean healPending = false;

    protected double shieldTimer = 0.0;
    protected double phaseDashTimer = 0.0;

    // Melee / Dash Hitbox Aktif
    protected Rectangle2D.Double activeMeleeHitbox = null;
    protected double meleeHitboxTimer = 0.0;
    protected double meleeOffsetX = 0.0;
    protected double meleeOffsetY = 0.0;
    protected double meleeWidth = 0.0;
    protected double meleeHeight = 0.0;
    protected int activeMeleeDamage = 0;
    protected double activeMeleeKnockback = 0.0;
    protected int activeMeleeEnergyGain = 0;
    protected int currentAttackId = 0;
    protected Color activeSlashColor = new Color(45, 212, 191);

    // Antrean proyektil & permintaan camera shake untuk WorldManager
    private final List<Projectile> pendingProjectiles = new ArrayList<>();
    private double pendingShakeIntensity = 0.0;
    private double pendingShakeDuration = 0.0;

    // Jejak afterimage untuk Dodge Roll & Phase Dash
    private final double[] ghostX = new double[4];
    private final double[] ghostY = new double[4];
    private final double[] ghostAlpha = new double[4];
    private int ghostWriteIdx = 0;
    private double ghostSampleTimer = 0.0;

    // Pencatatan pijakan aman & platform pijakan saat ini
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

    // Kontrak Polimorfik Karakter
    public abstract String getUnitName();
    public abstract String getRoleName();
    public abstract String getSkillName();
    public abstract int getSkillEnergyCost();
    protected abstract void performBasicAttack();
    protected abstract void useActiveSkill();
    protected abstract Color getPrimaryColor();
    protected abstract Color getVisorColor();

    @Override
    public void update(double dt) {
        updateTimers(dt);
    }

    public void update(double dt, InputHandler input, List<Platform> platforms, double mapWidth, double pitKillY) {
        updateTimers(dt);

        if (!isAlive()) {
            return;
        }

        // 1. Ikuti pergerakan MovingPlatform sebelum memproses input & fisika
        if (grounded && standingPlatform != null && standingPlatform.isSolid()) {
            x += standingPlatform.getDeltaX();
            y += standingPlatform.getDeltaY();
        }

        // 2. Proses Input Aksi
        handleInput(input);

        // 3. Resolusi Gerak & Tabrakan AABB Terpisah (X dulu, lalu Y)
        resolvePhysicsAndCollisions(dt, platforms, mapWidth);

        // 4. Sinkronkan posisi hitbox melee/phase-dash mengikuti badan karakter
        if (activeMeleeHitbox != null && meleeHitboxTimer > 0.0) {
            activeMeleeHitbox.setRect(x + meleeOffsetX, y + meleeOffsetY, meleeWidth, meleeHeight);
        }

        // 5. Rekam jejak afterimage saat Dodge Roll / Phase Dash
        updateAfterimages(dt);

        // 6. Rekam pijakan aman terakhir (khusus platform statis untuk edge-case jurang langit)
        if (grounded && standingPlatform != null && !(standingPlatform instanceof MovingPlatform)) {
            double cx = getCenterX();
            if (cx >= standingPlatform.getX() + 12 && cx <= standingPlatform.getX() + standingPlatform.getWidth() - 12) {
                lastSafeX = x;
                lastSafeY = standingPlatform.getY() - height;
            }
        }

        // 7. Deteksi jatuh ke jurang langit Stratos-01
        if (y > pitKillY) {
            fellIntoPit = true;
            hp = 0;
        }
    }

    private void updateTimers(double dt) {
        if (respawnIFrameTimer > 0.0) respawnIFrameTimer = Math.max(0.0, respawnIFrameTimer - dt);
        if (hitFlashTimer > 0.0) hitFlashTimer = Math.max(0.0, hitFlashTimer - dt);
        if (knockbackLockTimer > 0.0) knockbackLockTimer = Math.max(0.0, knockbackLockTimer - dt);
        if (dodgeTimer > 0.0) dodgeTimer = Math.max(0.0, dodgeTimer - dt);
        if (dodgeCooldownTimer > 0.0) dodgeCooldownTimer = Math.max(0.0, dodgeCooldownTimer - dt);
        if (attackLockTimer > 0.0) attackLockTimer = Math.max(0.0, attackLockTimer - dt);
        if (attackCooldownTimer > 0.0) attackCooldownTimer = Math.max(0.0, attackCooldownTimer - dt);
        if (shieldTimer > 0.0) shieldTimer = Math.max(0.0, shieldTimer - dt);

        if (phaseDashTimer > 0.0) {
            phaseDashTimer = Math.max(0.0, phaseDashTimer - dt);
            if (phaseDashTimer <= 0.0) {
                vx *= 0.25; // Rem halus di akhir Phase Dash
            }
        }

        if (meleeHitboxTimer > 0.0) {
            meleeHitboxTimer -= dt;
            if (meleeHitboxTimer <= 0.0) {
                meleeHitboxTimer = 0.0;
                activeMeleeHitbox = null;
            }
        }

        if (healLockTimer > 0.0) {
            healLockTimer -= dt;
            if (healLockTimer <= 0.0) {
                healLockTimer = 0.0;
                if (healPending && isAlive()) {
                    int healAmount = (int) Math.round(maxHp * 0.50);
                    hp = Math.min(maxHp, hp + healAmount);
                    healPending = false;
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
                ghostAlpha[i] = Math.max(0.0, ghostAlpha[i] - dt * 3.8);
            }
        }
        if (dodgeTimer > 0.0 || phaseDashTimer > 0.0) {
            ghostSampleTimer -= dt;
            if (ghostSampleTimer <= 0.0) {
                ghostX[ghostWriteIdx] = x;
                ghostY[ghostWriteIdx] = y;
                ghostAlpha[ghostWriteIdx] = phaseDashTimer > 0.0 ? 0.72 : 0.48;
                ghostWriteIdx = (ghostWriteIdx + 1) % ghostAlpha.length;
                ghostSampleTimer = 0.045;
            }
        } else {
            ghostSampleTimer = 0.0;
        }
    }

    private void handleInput(InputHandler input) {
        if (input == null) {
            return;
        }

        boolean moveLeft = input.isKeyDown(KeyEvent.VK_A);
        boolean moveRight = input.isKeyDown(KeyEvent.VK_D);
        boolean jumpPressed = input.isKeyJustPressed(KeyEvent.VK_SPACE);
        boolean attackPressed = input.isKeyJustPressed(KeyEvent.VK_J);
        boolean skillPressed = input.isKeyJustPressed(KeyEvent.VK_K);
        boolean dodgePressed = input.isKeyJustPressed(KeyEvent.VK_SHIFT) || input.isKeyJustPressed(KeyEvent.VK_L);
        boolean healPressed = input.isKeyJustPressed(KeyEvent.VK_Q) || input.isKeyJustPressed(KeyEvent.VK_H);

        if (dodgeTimer > 0.0 || phaseDashTimer > 0.0) {
            return;
        }

        if (knockbackLockTimer > 0.0) {
            return;
        }

        if (dodgePressed && canDodge()) {
            if (moveLeft && !moveRight) facingRight = false;
            else if (moveRight && !moveLeft) facingRight = true;
            startDodgeRoll();
            return;
        }

        if (healPressed && canUseRepairKit()) {
            useRepairKit();
        }

        if (attackPressed && canAttack()) {
            performBasicAttack();
        }

        if (skillPressed && canUseSkill()) {
            useActiveSkill();
            if (phaseDashTimer > 0.0) {
                return;
            }
        }

        if (attackLockTimer > 0.0) {
            vx *= 0.72;
        } else {
            double moveSpeedPx = baseMoveSpeed * SPEED_SCALE;
            if (healLockTimer > 0.0) {
                moveSpeedPx *= 0.28;
            }

            if (moveLeft && !moveRight) {
                vx = -moveSpeedPx;
                facingRight = false;
            } else if (moveRight && !moveLeft) {
                vx = moveSpeedPx;
                facingRight = true;
            } else {
                vx = 0.0;
            }
        }

        if (jumpPressed && grounded && attackLockTimer <= 0.0 && healLockTimer <= 0.0) {
            vy = JUMP_VELOCITY;
            grounded = false;
            standingPlatform = null;
        }
    }

    private void resolvePhysicsAndCollisions(double dt, List<Platform> platforms, double mapWidth) {
        // --- SUMBU X ---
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
            if (!p.isSolid()) continue;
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

        // --- SUMBU Y ---
        if (phaseDashTimer > 0.0) {
            vy = 0.0;
        } else {
            vy = Math.min(MAX_FALL_SPEED, vy + GRAVITY * dt);
        }

        y += vy * dt;
        grounded = false;
        standingPlatform = null;

        Rectangle2D.Double boundsY = getBounds();
        for (Platform p : platforms) {
            if (!p.isSolid()) continue;
            Rectangle2D.Double pb = p.getBounds();
            if (boundsY.intersects(pb)) {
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

    private void startDodgeRoll() {
        consumeStamina(DODGE_STAMINA_COST);
        dodgeTimer = DODGE_DURATION;
        dodgeCooldownTimer = DODGE_COOLDOWN;
        vx = facingRight ? DODGE_SPEED : -DODGE_SPEED;
    }

    protected void triggerMeleeAttack(double reachWidth, double reachHeight, double duration,
                                      double lockDuration, double cooldown, int damage,
                                      double knockback, int energyGain, Color slashColor) {
        currentAttackId++;
        this.meleeWidth = reachWidth;
        this.meleeHeight = reachHeight;
        this.meleeOffsetX = facingRight ? (width - 4) : (-reachWidth + 4);
        this.meleeOffsetY = (height - reachHeight) * 0.5;
        this.activeMeleeHitbox = new Rectangle2D.Double(x + meleeOffsetX, y + meleeOffsetY, reachWidth, reachHeight);
        this.meleeHitboxTimer = duration;
        this.attackLockTimer = lockDuration;
        this.attackCooldownTimer = cooldown;
        this.activeMeleeDamage = damage;
        this.activeMeleeKnockback = knockback;
        this.activeMeleeEnergyGain = energyGain;
        this.activeSlashColor = slashColor;
    }

    protected void triggerPhaseDash(double duration, double dashSpeed, int damage, double knockback) {
        currentAttackId++;
        this.phaseDashTimer = duration;
        this.vx = facingRight ? dashSpeed : -dashSpeed;
        this.vy = 0.0;
        this.meleeWidth = width + 24;
        this.meleeHeight = height + 4;
        this.meleeOffsetX = -12;
        this.meleeOffsetY = -2;
        this.activeMeleeHitbox = new Rectangle2D.Double(x + meleeOffsetX, y + meleeOffsetY, meleeWidth, meleeHeight);
        this.meleeHitboxTimer = duration;
        this.activeMeleeDamage = damage;
        this.activeMeleeKnockback = knockback;
        this.activeMeleeEnergyGain = 0; // Active skill tidak menambah energi
        this.activeSlashColor = new Color(232, 121, 249);
        requestCameraShake(4.5, 0.14);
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
            && attackLockTimer <= 0.0
            && healLockTimer <= 0.0
            && phaseDashTimer <= 0.0
            && stamina >= DODGE_STAMINA_COST;
    }

    public boolean canAttack() {
        return attackCooldownTimer <= 0.0
            && attackLockTimer <= 0.0
            && dodgeTimer <= 0.0
            && healLockTimer <= 0.0
            && phaseDashTimer <= 0.0;
    }

    public boolean canUseSkill() {
        return attackLockTimer <= 0.0
            && dodgeTimer <= 0.0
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
        return true;
    }

    // --- Implementasi Damageable + Enkapsulasi ---

    @Override
    public void takeDamage(int amount, double knockbackX) {
        if (!isAlive() || amount <= 0 || isInvincible()) {
            return;
        }

        int finalDamage = amount;
        if (shieldTimer > 0.0) {
            finalDamage = Math.max(1, (int) Math.round(amount * 0.20));
        }

        hp = Math.max(0, hp - finalDamage);
        hitFlashTimer = HIT_FLASH_DURATION;
        knockbackLockTimer = 0.14;
        vx = knockbackX;
        vy = Math.min(vy, -170.0);
        grounded = false;
        standingPlatform = null;
    }

    @Override
    public boolean isAlive() { return hp > 0; }

    @Override
    public int getHp() { return hp; }

    @Override
    public int getMaxHp() { return maxHp; }

    public boolean isInvincible() {
        return respawnIFrameTimer > 0.0 || dodgeTimer > 0.0 || phaseDashTimer > 0.0;
    }

    public boolean isRespawnProtected() { return respawnIFrameTimer > 0.0; }

    public boolean consumeStamina(double amount) {
        if (amount <= 0.0) return true;
        if (stamina < amount) return false;
        stamina = Math.max(0.0, stamina - amount);
        staminaRegenTimer = STAMINA_REGEN_DELAY;
        return true;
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

    // --- Enkapsulasi Upgrade Tech-Merchant ---

    public int getNextHpUpgradeCost() {
        return hpUpgradeLv < MAX_UPGRADE_LEVEL ? STAT_UPGRADE_COSTS[hpUpgradeLv] : -1;
    }

    public int getNextAtkUpgradeCost() {
        return atkUpgradeLv < MAX_UPGRADE_LEVEL ? STAT_UPGRADE_COSTS[atkUpgradeLv] : -1;
    }

    public int getNextKitUpgradeCost() {
        int idx = maxRepairKits - 3;
        return (maxRepairKits < MAX_REPAIR_KIT_CAP && idx >= 0 && idx < KIT_UPGRADE_COSTS.length)
            ? KIT_UPGRADE_COSTS[idx] : -1;
    }

    public boolean upgradeMaxHp() {
        int cost = getNextHpUpgradeCost();
        if (cost < 0 || skillPoints < cost) return false;
        skillPoints -= cost;
        hpUpgradeLv++;
        maxHp = baseMaxHp + (hpUpgradeLv * 20);
        hp = Math.min(maxHp, hp + 20);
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
        this.attackLockTimer = 0.0;
        this.shieldTimer = 0.0;
        this.phaseDashTimer = 0.0;
        this.activeMeleeHitbox = null;
        this.meleeHitboxTimer = 0.0;
        this.pendingProjectiles.clear();
        refillAtCheckpoint();
    }

    // --- Rendering Visual Android Cyberpunk ---

    @Override
    public void render(Graphics2D g2, Camera camera) {
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        // 1. Render afterimage trail saat Dodge Roll / Phase Dash
        Color trailColor = phaseDashTimer > 0.0 ? getVisorColor() : getPrimaryColor();
        for (int i = 0; i < ghostAlpha.length; i++) {
            if (ghostAlpha[i] > 0.02) {
                int gx = camera.worldToScreenX(ghostX[i]);
                int gy = camera.worldToScreenY(ghostY[i]);
                int alpha = (int) (ghostAlpha[i] * 175);
                g2.setColor(new Color(trailColor.getRed(), trailColor.getGreen(), trailColor.getBlue(), alpha));
                g2.fillRect(gx + 3, gy + 4, sw - 6, sh - 6);
            }
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);

        int drawY = sy;
        int drawH = sh;
        if (dodgeTimer > 0.0) {
            drawH = (int) (sh * 0.66);
            drawY = sy + (sh - drawH);
        }

        // 2. Aura proteksi Respawn
        if (respawnIFrameTimer > 0.0) {
            int auraAlpha = (int) (55 + 45 * (respawnIFrameTimer / RESPAWN_IFRAME_DURATION));
            g2.setColor(new Color(45, 212, 191, auraAlpha));
            g2.fillRect(sx - 6, drawY - 6, sw + 12, drawH + 12);
            g2.setColor(new Color(94, 234, 212, Math.min(220, auraAlpha + 90)));
            g2.drawRect(sx - 6, drawY - 6, sw + 12, drawH + 12);
        }

        // 3. Siluet Android Taktis
        Color baseColor = dodgeTimer > 0.0 ? new Color(71, 85, 105)
                        : (phaseDashTimer > 0.0 ? getVisorColor() : getPrimaryColor());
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

        g2.setColor(getVisorColor());
        int visorX = facingRight ? (sx + sw - 16) : (sx + 6);
        g2.fillRect(visorX, drawY + 5, 10, 5);

        // 4. White Hit-Flash saat menerima damage (modern, tidak menghilang)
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

        // 5. Visual Energy Shield (Cyber-Vanguard)
        if (shieldTimer > 0.0) {
            g2.setColor(new Color(56, 189, 248, 65));
            g2.fillRect(sx - 10, drawY - 8, sw + 20, drawH + 16);
            g2.setColor(new Color(56, 189, 248));
            g2.drawRect(sx - 10, drawY - 8, sw + 20, drawH + 16);
        }

        // 6. Visual Heal Lock (Repair Kit 0,8 detik)
        if (healLockTimer > 0.0) {
            double progress = 1.0 - (healLockTimer / HEAL_LOCK_DURATION);
            g2.setColor(new Color(16, 185, 129, 70));
            g2.fillRect(sx - 4, sy - 4, sw + 8, sh + 8);
            g2.setColor(new Color(15, 23, 42));
            g2.fillRect(sx - 6, sy - 14, sw + 12, 6);
            g2.setColor(new Color(52, 211, 153));
            g2.fillRect(sx - 6, sy - 14, (int) ((sw + 12) * progress), 6);
        }

        // 7. Visual Tebasan Melee / Aura Phase Dash Aktif
        if (activeMeleeHitbox != null && meleeHitboxTimer > 0.0) {
            int mx = camera.worldToScreenX(activeMeleeHitbox.x);
            int my = camera.worldToScreenY(activeMeleeHitbox.y);
            int mw = (int) Math.round(activeMeleeHitbox.width);
            int mh = (int) Math.round(activeMeleeHitbox.height);
            g2.setColor(new Color(activeSlashColor.getRed(), activeSlashColor.getGreen(), activeSlashColor.getBlue(), 125));
            g2.fillRect(mx, my, mw, mh);
            g2.setColor(new Color(240, 253, 250));
            g2.drawRect(mx, my, mw - 1, mh - 1);
        }
    }

    // --- Getters ---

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
    public boolean isHealing() { return healLockTimer > 0.0; }
    public boolean isShieldActive() { return shieldTimer > 0.0; }
    public double getShieldTimer() { return shieldTimer; }

    public Rectangle2D.Double getActiveMeleeHitbox() { return activeMeleeHitbox; }
    public int getActiveMeleeDamage() { return activeMeleeDamage; }
    public double getActiveMeleeKnockback() { return activeMeleeKnockback; }
    public int getActiveMeleeEnergyGain() { return activeMeleeEnergyGain; }
    public int getCurrentAttackId() { return currentAttackId; }
}