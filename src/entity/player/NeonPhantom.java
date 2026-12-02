package entity.player;

import java.awt.Color;

public class NeonPhantom extends PlayableCharacter {

    private static final int BASE_HP = 115;
    private static final double BASE_STAMINA = 120.0;
    private static final double BASE_SPEED = 4.9;
    private static final int BASE_ATK = 15;

    private static final int ENERGY_GAIN_PER_HIT = 12;
    private static final int DASH_ENERGY_COST = 35;
    private static final int BASE_DASH_DAMAGE = 35;

    public NeonPhantom(double x, double y) {
        super(x, y, BASE_HP, BASE_STAMINA, BASE_SPEED, BASE_ATK);
    }

    @Override
    public String getUnitName() { return "Neon-Phantom"; }

    @Override
    public String getRoleName() { return "Assassin"; }

    @Override
    public String getSkillName() { return "Phase Dash"; }

    @Override
    public int getSkillEnergyCost() { return DASH_ENERGY_COST; }

    @Override
    protected void performBasicAttack(boolean aimUp) {
        if (aimUp) {
            // Anti-Air Rising Twin-Blade (W + J): super cepat ke atas
            triggerMeleeAttack(
                64.0, 70.0, 0.10, 0.09, 0.18,
                getAttackDamage(), 170.0, ENERGY_GAIN_PER_HIT,
                new Color(232, 121, 249), true, 0.0
            );
        } else {
            triggerMeleeAttack(
                58.0, 40.0, 0.10, 0.09, 0.18,
                getAttackDamage(), 190.0, ENERGY_GAIN_PER_HIT,
                new Color(232, 121, 249), false, 150.0
            );
        }
    }

    @Override
    protected void useActiveSkill(boolean aimUp) {
        if (!consumeEnergy(DASH_ENERGY_COST)) {
            return;
        }
        int dashDamage = BASE_DASH_DAMAGE + (getAtkUpgradeLv() * 6);
        if (aimUp) {
            // W + K: Diagonal Anti-Air Phase Dash menebas musuh terbang sambil kebal
            double dashVx = facingRight ? 620.0 : -620.0;
            double dashVy = -580.0;
            triggerPhaseDash(0.22, dashVx, dashVy, dashDamage, 240.0);
        } else {
            double dashVx = facingRight ? 880.0 : -880.0;
            triggerPhaseDash(0.22, dashVx, 0.0, dashDamage, 250.0);
        }
    }

    @Override
    protected Color getPrimaryColor() { return new Color(147, 51, 234); }

    @Override
    protected Color getVisorColor() { return new Color(244, 114, 182); }
}