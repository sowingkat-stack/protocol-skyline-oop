package entity;

import core.Camera;
import core.WorldContext;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public interface Interactable {
    void interact(Entity actor, WorldContext world);
    String getPromptText();
    boolean canInteract(Entity actor);
    Rectangle2D.Double getInteractionBounds();

    default void updateInteractable(double dt) {}
    default void renderInteractable(Graphics2D g2, Camera camera) {}
}