package core;

import java.awt.Color;

/**
 * 6 Tingkat Kesulitan PROTOCOL: SKYLINE.
 * Mengatur skala HP, Damage, Tempo, siklus Laser, jendela Dodge, dan AI Tier (pola & kecerdasan).
 */
public enum Difficulty {
    VERY_EASY(
        "VERY EASY", 0,
        1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 0.00,
        new Color(52, 211, 153),
        "Baseline santai — pola musuh standar, cocok untuk belajar mekanik."
    ),
    EASY(
        "EASY", 1,
        1.25, 1.15, 0.94, 0.92, 1.08, 1.06, 1.05, 0.94, 1.00, 0.15,
        new Color(45, 212, 191),
        "HP +25%, DMG +15% — musuh lebih sigap & jeda recovery lebih rapat."
    ),
    NORMAL(
        "NORMAL", 2,
        1.55, 1.35, 0.86, 0.84, 1.18, 1.14, 1.15, 0.88, 0.92, 0.38,
        new Color(56, 189, 248),
        "HP +55%, DMG +35% — AI Predictive Aim, Heal-Punish, & pola kombo P2 baru."
    ),
    HARD(
        "HARD", 3,
        1.95, 1.60, 0.78, 0.75, 1.28, 1.22, 1.30, 0.82, 0.85, 0.62,
        new Color(250, 204, 21),
        "HP x1.95, DMG x1.6 — Mid-Combo Tracking, Dual-Height Laser, & Drone Evasion."
    ),
    VERY_HARD(
        "VERY HARD", 4,
        2.40, 1.90, 0.70, 0.66, 1.38, 1.30, 1.50, 0.76, 0.78, 0.82,
        new Color(249, 115, 22),
        "HP x2.4, DMG x1.9 — 3-Hit Tracking Combo, Double Charge, & 3-Stage Boss Chain."
    ),
    EXTREME(
        "EXTREME", 5,
        3.00, 2.30, 0.62, 0.56, 1.50, 1.40, 1.75, 0.70, 0.70, 0.96,
        new Color(239, 68, 68),
        "HP x3.0, DMG x2.3 — Boss P2 aktif di 60% HP, prediksi penuh, & serangan brutal."
    );

    private final String displayName;
    private final int aiTier;
    private final double hpMult;
    private final double dmgMult;
    private final double telegraphMult;
    private final double recoveryMult;
    private final double projSpeedMult;
    private final double moveSpeedMult;
    private final double spMult;
    private final double laserCycleMult;
    private final double evasionWindowScale;
    private final double leadFactor;
    private final Color badgeColor;
    private final String description;

    Difficulty(String displayName, int aiTier,
               double hpMult, double dmgMult,
               double telegraphMult, double recoveryMult,
               double projSpeedMult, double moveSpeedMult,
               double spMult, double laserCycleMult,
               double evasionWindowScale, double leadFactor,
               Color badgeColor, String description) {
        this.displayName = displayName;
        this.aiTier = aiTier;
        this.hpMult = hpMult;
        this.dmgMult = dmgMult;
        this.telegraphMult = telegraphMult;
        this.recoveryMult = recoveryMult;
        this.projSpeedMult = projSpeedMult;
        this.moveSpeedMult = moveSpeedMult;
        this.spMult = spMult;
        this.laserCycleMult = laserCycleMult;
        this.evasionWindowScale = evasionWindowScale;
        this.leadFactor = leadFactor;
        this.badgeColor = badgeColor;
        this.description = description;
    }

    public int scaleHp(int baseHp) {
        return Math.max(1, (int) Math.round(baseHp * hpMult));
    }

    public int scaleDamage(int baseDamage) {
        return Math.max(1, (int) Math.round(baseDamage * dmgMult));
    }

    public int scaleSp(int baseSp) {
        return Math.max(1, (int) Math.round(baseSp * spMult));
    }

    public double scaleTelegraph(double baseSeconds) {
        return Math.max(0.24, baseSeconds * telegraphMult);
    }

    public double scaleRecovery(double baseSeconds) {
        return Math.max(0.32, baseSeconds * recoveryMult);
    }

    public double scaleProjSpeed(double baseSpeed) {
        return baseSpeed * projSpeedMult;
    }

    public double scaleMoveSpeed(double baseSpeed) {
        return baseSpeed * moveSpeedMult;
    }

    public boolean canTrackMidCombo() { return aiTier >= 3; }
    public boolean canPunishHeal() { return aiTier >= 2; }
    public boolean hasEvasiveAI() { return aiTier >= 3; }

    public Difficulty next() {
        Difficulty[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public Difficulty previous() {
        Difficulty[] all = values();
        return all[(ordinal() - 1 + all.length) % all.length];
    }

    public String getDisplayName() { return displayName; }
    public int getAiTier() { return aiTier; }
    public double getHpMult() { return hpMult; }
    public double getDmgMult() { return dmgMult; }
    public double getLaserCycleMult() { return laserCycleMult; }
    public double getEvasionWindowScale() { return evasionWindowScale; }
    public double getLeadFactor() { return leadFactor; }
    public Color getBadgeColor() { return badgeColor; }
    public String getDescription() { return description; }
}