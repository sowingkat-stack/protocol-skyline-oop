package entity.player;

import core.SoundManager;
import core.SoundManager.Sfx;
import entity.combat.Projectile;

import java.awt.Color;

public class TechnoArcanist extends PlayableCharacter {

    private static final int BASE_HP = 175;
    private static final double BASE_STAMINA = 100.0;
    private static final double BASE_SPEED = 3.9;
    private static final int BASE_ATK = 17;

    private static final int ENERGY_GAIN_PER_HIT = 11;
    private static final int BEAM_ENERGY_COST = 50;
    private static final int BASE_BEAM_DAMAGE = 64;

    public TechnoArcanist(double x, double y) {
        super(x, y, BASE_HP, BASE_STAMINA, BASE_SPEED, BASE_ATK);
    }

    @Override
    public String getUnitName() { return "Techno-Arcanist"; }

    @Override
    public String getRoleName() { return "Ranged"; }

    @Override
    public String getSkillName() { return "Charged Beam"; }

    @Override
    public int getSkillEnergyCost() { return BEAM_ENERGY_COST; }

    @Override
    protected void performBasicAttack(boolean aimUp) {
        double dirX;
        double dirY;
        double spawnX;
        double spawnY;

        if (aimUp) {
            if (moveInputLeft && !moveInputRight) {
                dirX = -0.707;
                dirY = -0.707;
                spawnX = x - 8;
                spawnY = y - 6;
            } else if (moveInputRight && !moveInputLeft) {
                dirX = 0.707;
                dirY = -0.707;
                spawnX = x + width - 4;
                spawnY = y - 6;
            } else {
                dirX = 0.0;
                dirY = -1.0;
                spawnX = getCenterX() - 5;
                spawnY = y - 18;
            }
        } else {
            dirX = facingRight ? 1.0 : -1.0;
            dirY = 0.0;
            spawnX = facingRight ? (x + width + 2) : (x - 24);
            spawnY = y + height * 0.40;
        }

        spawnProjectile(Projectile.createArcanistBolt(spawnX, spawnY, dirX, dirY, getAttackDamage(), ENERGY_GAIN_PER_HIT));
        SoundManager.getInstance().play(Sfx.SHOOT_PLAYER, 0.85f);

        this.attackLockTimer = 0.11;
        this.attackCooldownTimer = 0.30;
    }

    @Override
    protected void useActiveSkill(boolean aimUp) {
        if (!consumeEnergy(BEAM_ENERGY_COST)) {
            return;
        }
        int beamDamage = BASE_BEAM_DAMAGE + (getAtkUpgradeLv() * 9);

        if (aimUp) {
            spawnProjectile(Projectile.createVerticalChargedBeam(getCenterX(), y - 2, beamDamage));
            this.vy = Math.max(this.vy, 90.0);
        } else {
            double originX = facingRight ? (x + width + 4) : (x - 4);
            double centerY = y + height * 0.44;
            spawnProjectile(Projectile.createChargedBeam(originX, centerY, facingRight, beamDamage));
            this.vx = facingRight ? -90.0 : 90.0;
        }

        this.attackLockTimer = 0.18;
        this.attackCooldownTimer = 0.32;
        requestCameraShake(7.5, 0.22);
        SoundManager.getInstance().play(Sfx.CHARGED_BEAM);
    }

    @Override
    protected Color getPrimaryColor() { return new Color(13, 148, 136); }

    @Override
    protected Color getVisorColor() { return new Color(103, 232, 249); }
}