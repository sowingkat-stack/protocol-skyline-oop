package entity.player;

import entity.combat.Projectile;

import java.awt.Color;

public class TechnoArcanist extends PlayableCharacter {

    private static final int BASE_HP = 95;
    private static final double BASE_STAMINA = 100.0;
    private static final double BASE_SPEED = 3.8;
    private static final int BASE_ATK = 17;

    private static final int ENERGY_GAIN_PER_HIT = 12;
    private static final int BEAM_ENERGY_COST = 50;
    private static final int BASE_BEAM_DAMAGE = 58;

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
    protected void performBasicAttack() {
        // Proyektil energi lurus jarak jauh (17 dmg + 5/lv, +12 Energi saat kena musuh)
        double spawnX = facingRight ? (x + width + 2) : (x - 24);
        double spawnY = y + height * 0.42;
        spawnProjectile(Projectile.createArcanistBolt(spawnX, spawnY, facingRight, getAttackDamage(), ENERGY_GAIN_PER_HIT));

        this.attackLockTimer = 0.14;
        this.attackCooldownTimer = 0.28;
    }

    @Override
    protected void useActiveSkill() {
        // Charged Beam: sinar energi tembus banyak musuh (58 dmg + 8/lv, biaya 50 Energi)
        if (!consumeEnergy(BEAM_ENERGY_COST)) {
            return;
        }
        int beamDamage = BASE_BEAM_DAMAGE + (getAtkUpgradeLv() * 8);
        double originX = facingRight ? (x + width + 4) : (x - 4);
        double centerY = y + height * 0.44;

        spawnProjectile(Projectile.createChargedBeam(originX, centerY, facingRight, beamDamage));

        this.attackLockTimer = 0.26;
        this.attackCooldownTimer = 0.36;
        // Recoil ringan & getaran kamera untuk sensasi tembakan berat
        this.vx = facingRight ? -110.0 : 110.0;
        requestCameraShake(7.5, 0.22);
    }

    @Override
    protected Color getPrimaryColor() { return new Color(13, 148, 136); }

    @Override
    protected Color getVisorColor() { return new Color(103, 232, 249); }
}