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
    public String getUnitName() {
        return "Cyber-Vanguard";
    }

    @Override
    public String getRoleName() {
        return "Melee";
    }

    @Override
    protected void performBasicAttack() {
        // Tebasan plasma greatsword berat: jangkauan lebar, animation lock terasa, knockback kuat
        triggerMeleeAttack(
            68.0,               // reachWidth
            44.0,               // reachHeight
            0.16,               // active hitbox duration
            0.26,               // animation commitment lock
            0.42,               // total cooldown
            getAttackDamage(),  // 24 + 5/lv
            340.0,              // knockback kuat
            ENERGY_GAIN_PER_HIT // +15 Energi saat kena musuh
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
        }
    }

    @Override
    protected Color getPrimaryColor() {
        return new Color(37, 99, 235); // Biru baja taktis
    }

    @Override
    protected Color getVisorColor() {
        return new Color(56, 189, 248); // Cyan menyala
    }
}