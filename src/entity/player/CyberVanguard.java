package entity.player;

import java.awt.Color;

public class CyberVanguard extends PlayableCharacter {

    private static final int BASE_HP = 140;
    private static final double BASE_STAMINA = 100.0;
    private static final double BASE_SPEED = 3.7;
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
    protected void performBasicAttack(boolean aimUp) {
        if (aimUp) {
            // Anti-Air Plasma Uppercut (W + J): jangkauan tinggi menyapu musuh terbang
            triggerMeleeAttack(
                76.0, 74.0, 0.15, 0.17, 0.32,
                getAttackDamage(), 260.0, ENERGY_GAIN_PER_HIT,
                new Color(56, 189, 248), true, 0.0
            );
        } else {
            // Tebasan plasma greatsword berat: cepat, knockback kuat, bisa di-dodge-cancel
            triggerMeleeAttack(
                74.0, 48.0, 0.15, 0.17, 0.34,
                getAttackDamage(), 340.0, ENERGY_GAIN_PER_HIT,
                new Color(56, 189, 248), false, 120.0
            );
        }
    }

    @Override
    protected void useActiveSkill(boolean aimUp) {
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