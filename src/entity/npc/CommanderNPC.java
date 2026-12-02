package entity.npc;

import core.WorldContext;
import entity.Entity;

import java.awt.Color;

public class CommanderNPC extends NPC {

    public CommanderNPC(double x, double floorY) {
        super("Komandan Vance", "COMMANDER", x, floorY);
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        if (!world.isMap1GateUnlocked()) {
            world.unlockMap1Gate();
            world.openDialog(
                npcName + " [MARKAS PUSAT]",
                "Unit aktif! Sindikat Red Eclipse menguasai inti energi kota melayang Stratos-01. " +
                "Saya baru membuka Gerbang Sektor 1 di sebelah kanan. Kumpulkan Skill Points dari musuh, " +
                "sinkronkan setiap Uplink Node, dan waspada: jika kau gugur, poinmu jatuh di tempat. " +
                "Hentikan Komandan Vex di Sektor 4!"
            );
        } else {
            world.openDialog(
                npcName + " [MARKAS PUSAT]",
                "Gerbang Sektor 1 sudah terbuka. Gunakan Tech-Merchant di Sektor 2 dan 3 untuk " +
                "meng-upgrade armor, senjata, dan kapasitas Repair Kit sebelum menghadapi Ruang Kendali Utama."
            );
        }
    }

    @Override
    public String getPromptText() {
        return "Bicara dengan Komandan Vance";
    }

    @Override
    protected Color getCoatColor() {
        return new Color(30, 64, 175);
    }

    @Override
    protected Color getAccentColor() {
        return new Color(56, 189, 248);
    }
}