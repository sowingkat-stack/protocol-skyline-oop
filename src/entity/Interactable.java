package entity;

import core.WorldContext;

import java.awt.geom.Rectangle2D;

public interface Interactable {
    void interact(Entity actor, WorldContext world);
    String getPromptText();
    boolean canInteract(Entity actor);
    Rectangle2D.Double getInteractionBounds();
}