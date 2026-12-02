package entity.npc;

import core.WorldContext;
import entity.Entity;

import java.awt.Color;

public class TechMerchantNPC extends NPC {

    public TechMerchantNPC(String name, double x, double floorY) {
        super(name, "MERCHANT", x, floorY);
    }

    @Override
    public void interact(Entity actor, WorldContext world) {
        world.openShop();
    }

    @Override
    public String getPromptText() {
        return "Buka Terminal Upgrade (" + npcName + ")";
    }

    @Override
    protected Color getCoatColor() {
        return new Color(6, 95, 70);
    }

    @Override
    protected Color getAccentColor() {
        return new Color(52, 211, 153);
    }
}