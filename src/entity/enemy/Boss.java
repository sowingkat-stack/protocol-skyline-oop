package entity.enemy;

import core.Camera;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;

public abstract class Boss extends Enemy {

    protected final String bossTitle;
    protected final double arenaMinX;
    protected final double arenaMaxX;
    protected final double triggerX;

    protected boolean engaged = false;
    protected boolean permanentlyDefeated = false;

    private double pendingShakeIntensity = 0.0;
    private double pendingShakeDuration = 0.0;

    public Boss(String bossTitle, double x, double y, double width, double height,
                int maxHp, int skillPointReward,
                double arenaMinX, double arenaMaxX, double triggerX) {
        super(x, y, width, height, maxHp, skillPointReward);
        this.bossTitle = bossTitle;
        this.arenaMinX = arenaMinX;
        this.arenaMaxX = arenaMaxX;
        this.triggerX = triggerX;
        this.knockbackImmune = true;
        this.facingRight = false;
    }

    public void engage() {
        if (!permanentlyDefeated && isAlive()) {
            this.engaged = true;
            onEngage();
        }
    }

    protected void onEngage() {
        enterState(AIState.CHASE, 0.0);
    }

    @Override
    public void takeDamage(int amount, double knockbackX) {
        // Mencegah boss di-cheese dari luar arena sebelum duel dimulai
        if (!engaged || permanentlyDefeated) {
            return;
        }
        super.takeDamage(amount, knockbackX);
    }

    public void markPermanentlyDefeated() {
        this.permanentlyDefeated = true;
        this.engaged = false;
        this.hp = 0;
        this.active = false;
        this.activeAttackHitbox = null;
    }

    public void resetBossFight() {
        if (permanentlyDefeated) {
            this.hp = 0;
            this.active = false;
            this.engaged = false;
            return;
        }
        super.resetToSpawn();
        this.engaged = false;
        this.facingRight = false;
        this.pendingShakeIntensity = 0.0;
        this.pendingShakeDuration = 0.0;
        onBossReset();
    }

    protected void onBossReset() {}

    @Override
    public void resetToSpawn() {
        // Boss yang sudah dikalahkan permanen tidak akan respawn di Checkpoint
        resetBossFight();
    }

    protected void requestCameraShake(double intensity, double duration) {
        this.pendingShakeIntensity = Math.max(this.pendingShakeIntensity, intensity);
        this.pendingShakeDuration = Math.max(this.pendingShakeDuration, duration);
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

    @Override
    protected void renderHealthBarAndTelegraph(Graphics2D g2, Camera camera) {
        // Boss memakai HUD Health Bar besar di bawah layar; di atas kepala hanya tampilkan tanda ! saat TELEGRAPH
        if (aiState == AIState.TELEGRAPH) {
            int sx = camera.worldToScreenX(x);
            int sy = camera.worldToScreenY(y);
            int sw = (int) Math.round(width);
            g2.setFont(new Font("Consolas", Font.BOLD, 22));
            g2.setColor(new Color(250, 204, 21));
            g2.drawString("!", sx + sw / 2 - 6, sy - 14);
        }
    }

    public int getPhase() {
        return (hp <= maxHp / 2) ? 2 : 1;
    }

    public String getBossTitle() { return bossTitle; }
    public double getTriggerX() { return triggerX; }
    public double getArenaMinX() { return arenaMinX; }
    public double getArenaMaxX() { return arenaMaxX; }
    public boolean isEngaged() { return engaged; }
    public boolean isPermanentlyDefeated() { return permanentlyDefeated; }
}