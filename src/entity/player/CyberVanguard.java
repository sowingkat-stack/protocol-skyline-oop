package entity.player;

import java.awt.Color;

public class CyberVanguard extends PlayableCharacter {

    private static final int BASE_HP = 140;
    private static final double BASE_STAMINA = 100.0;
    private static final double BASE_SPEED = 3.6;
    private static final int BASE_ATK = 24;

    private static final int ENERGY_GAIN_PER_HIT = 15;
    private static final int SHIELD_ENERGY_COST = 40;
    private static final double SHIELD_DURATION = 2.5;

    public CyberVanguard(double x, double y) {
        super(x, y, BASE_HP, BASE_STAMINA, BASE_SPEED, BASE_ATK);
    }

    @Override
    public String getUnitName() { return "Cyber-Vanguard"; }

    @Override
    public String getRoleName() { return "Melee"; }

    @Override
    public String getSkillName() { return "Energy Shield"; }

    @Override
    public int getSkillEnergyCost() { return SHIELD_ENERGY_COST; }

    @Override
    protected void performBasicAttack() {
        // Tebasan plasma greatsword berat: jangkauan lebar, knockback kuat, +15 Energi/hit
        triggerMeleeAttack(
            68.0, 44.0, 0.16, 0.25, 0.42,
            getAttackDamage(), 340.0, ENERGY_GAIN_PER_HIT,
            new Color(56, 189, 248)
        );
    }

    @Override
    protected void useActiveSkill() {
        // Energy Shield: meredam 80% damage selama 2,5 detik (biaya 40 Energi)
        if (shieldTimer > 0.0) {
            return;
        }
        if (consumeEnergy(SHIELD_ENERGY_COST)) {
            shieldTimer = SHIELD_DURATION;
            requestCameraShake(3.0, 0.10);
        }
    }

    @Override
    protected Color getPrimaryColor() { return new Color(37, 99, 235); }

    @Override
    protected Color getVisorColor() { return new Color(56, 189, 248); }
}