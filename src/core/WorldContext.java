package core;

/**
 * Kontrak layanan dunia untuk objek Interactable (NPC, Checkpoint, Gate, Console).
 * Akan diimplementasikan penuh oleh WorldManager di Step 4 & Step 7-9.
 */
public interface WorldContext {
    void activateCheckpoint(int mapId, double spawnX, double spawnY);
    void collectDroppedPoints();
    void openDialog(String speaker, String text);
    void openShop();
    void unlockMap1Gate();
    void unlockMap3Shortcut();
    void enterBossArena();
    void triggerVictory();
    void showNotification(String message);
    boolean isMap1GateUnlocked();
    boolean isMap3ShortcutUnlocked();
    boolean isFinalBossDefeated();
    boolean isInBossFight();
}