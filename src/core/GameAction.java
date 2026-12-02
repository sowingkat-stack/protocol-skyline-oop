package core;

public enum GameAction {
    MOVE_LEFT("Move Left", true),
    MOVE_RIGHT("Move Right", true),
    AIM_UP("Aim Up (Anti-Air)", true),
    JUMP("Jump / Jet Jump", false),
    ATTACK("Basic Attack", false),
    SKILL("Active Skill", false),
    DODGE("Dodge Roll", false),
    HEAL("Repair Kit (Heal)", false),
    INTERACT("Interact", false),
    PAUSE("Pause / Menu", false);

    private final String displayName;
    private final boolean directional;

    GameAction(String displayName, boolean directional) {
        this.displayName = displayName;
        this.directional = directional;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isDirectional() {
        return directional;
    }
}