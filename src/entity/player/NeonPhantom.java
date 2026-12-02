package entity.player;

import java.awt.Color;

public class NeonPhantom extends PlayableCharacter {

    private static final int BASE_HP = 115;
    private static final double BASE_STAMINA = 120.0;
    private static final double BASE_SPEED = 4.8;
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
    protected void performBasicAttack() {
        // Tebasan kilat berkecepatan tinggi (15 dmg + 5/lv, cooldown singkat, +12 Energi/hit)
        triggerMeleeAttack(
            52.0, 36.0, 0.10, 0.12, 0.22,
            getAttackDamage(), 190.0, ENERGY_GAIN_PER_HIT,
            new Color(232, 121, 249)
        );
    }

    @Override
    protected void useActiveSkill() {
        // Phase Dash: melesat tembus musuh + kebal sesaat + 35 dmg (+6/lv, biaya 35 Energi)
        if (!consumeEnergy(DASH_ENERGY_COST)) {
            return;
        }
        int dashDamage = BASE_DASH_DAMAGE + (getAtkUpgradeLv() * 6);
        triggerPhaseDash(0.22, 860.0, dashDamage, 250.0);
    }

    @Override
    protected Color getPrimaryColor() { return new Color(147, 51, 234); }

    @Override
    protected Color getVisorColor() { return new Color(244, 114, 182); }
}