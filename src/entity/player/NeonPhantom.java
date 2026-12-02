package entity.player;

import core.SoundManager;
import core.SoundManager.Sfx;
import entity.enemy.Enemy;

import java.awt.Color;

/**
 * Remake Role Assassin: NEON-PHANTOM
 * - Pasif BACKSTAB / EXECUTE: +35% CRIT damage saat menyerang punggung musuh atau fase RECOVERY.
 * - Active Skill PHANTOM EXECUTION (35 ENG): Melesat cepat menembus target dengan ledakan tebasan
 *   (60 + 9/lv DMG; x1.42 CRIT jika musuh HP <= 45% atau RECOVERY) + KILL RESET (+20 ENG & +35 STA).
 */
public class NeonPhantom extends PlayableCharacter {

    private static final int BASE_HP = 110;
    private static final double BASE_STAMINA = 130.0;
    private static final double BASE_SPEED = 5.0;
    private static final int BASE_ATK = 17;

    private static final int ENERGY_GAIN_PER_HIT = 14;
    private static final int EXECUTION_ENERGY_COST = 35;
    private static final int BASE_EXECUTION_DAMAGE = 60;

    public NeonPhantom(double x, double y) {
        super(x, y, BASE_HP, BASE_STAMINA, BASE_SPEED, BASE_ATK);
    }

    @Override
    public String getUnitName() { return "Neon-Phantom"; }

    @Override
    public String getRoleName() { return "Assassin"; }

    @Override
    public String getSkillName() { return "Phantom Execution"; }

    @Override
    public int getSkillEnergyCost() { return EXECUTION_ENERGY_COST; }

    @Override
    protected void performBasicAttack(boolean aimUp) {
        SoundManager.getInstance().play(Sfx.SLASH_FAST);
        if (aimUp) {
            triggerMeleeAttack(
                66.0, 74.0, 0.11, 0.09, 0.20,
                getAttackDamage(), 170.0, ENERGY_GAIN_PER_HIT,
                new Color(232, 121, 249), true, 0.0
            );
        } else {
            triggerMeleeAttack(
                62.0, 42.0, 0.11, 0.09, 0.20,
                getAttackDamage(), 195.0, ENERGY_GAIN_PER_HIT,
                new Color(232, 121, 249), false, 155.0
            );
        }
    }

    @Override
    protected void useActiveSkill(boolean aimUp) {
        if (!consumeEnergy(EXECUTION_ENERGY_COST)) {
            return;
        }
        int execDamage = BASE_EXECUTION_DAMAGE + (getAtkUpgradeLv() * 9);
        if (aimUp) {
            // Diagonal Anti-Air Execution menebas Drone & VALKYRIE-07
            double dashVx = facingRight ? 660.0 : -660.0;
            double dashVy = -600.0;
            triggerPhaseExecution(0.20, dashVx, dashVy, execDamage, 260.0);
        } else {
            double dashVx = facingRight ? 940.0 : -940.0;
            triggerPhaseExecution(0.20, dashVx, 0.0, execDamage, 280.0);
        }
    }

    @Override
    public int computeMeleeDamageForTarget(Enemy target, boolean[] critOut) {
        int dmg = activeMeleeDamage;
        boolean crit = false;

        if (target != null) {
            boolean targetRecovering = (target.getAiState() == Enemy.AIState.RECOVERY);
            if (activeMeleeIsSkill) {
                boolean lowHp = target.getHp() <= (int) Math.round(target.getMaxHp() * 0.45);
                if (lowHp || targetRecovering) {
                    dmg = (int) Math.round(dmg * 1.42);
                    crit = true;
                }
            } else {
                boolean backstab = (facingRight && target.isFacingRight() && getCenterX() < target.getCenterX())
                    || (!facingRight && !target.isFacingRight() && getCenterX() > target.getCenterX());
                if (backstab || targetRecovering) {
                    dmg = (int) Math.round(dmg * 1.35);
                    crit = true;
                }
            }
        }

        if (critOut != null && critOut.length > 0) {
            critOut[0] = crit;
        }
        return dmg;
    }

    @Override
    public boolean onSkillKillReward() {
        addEnergy(20);
        addStamina(35.0);
        attackCooldownTimer = 0.0;
        dodgeCooldownTimer = 0.0;
        return true;
    }

    @Override
    protected Color getPrimaryColor() { return new Color(147, 51, 234); }

    @Override
    protected Color getVisorColor() { return new Color(244, 114, 182); }
}